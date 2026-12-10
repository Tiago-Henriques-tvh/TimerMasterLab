package com.tiagohenriques.project.timermasterlab.data.shared

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

data class FirebaseConnection(val connected: Boolean = false, val clockOffsetMillis: Long? = null)

class SharedRequestException(message: String, cause: Throwable? = null) : Exception(message, cause)

class SharedCodeCollisionException : Exception("Session code already exists.")

class FirebaseSharedTrials {
    private val gson = Gson()

    private fun app(): FirebaseApp = try {
        FirebaseApp.getInstance()
    } catch (e: IllegalStateException) {
        throw SharedRequestException("Firebase is not configured in this build.", e)
    }

    private fun database(): FirebaseDatabase = FirebaseDatabase.getInstance(app())

    suspend fun authenticate() {
        val auth = FirebaseAuth.getInstance(app())
        if (auth.currentUser == null) auth.signInAnonymously().await()
    }

    fun connection(): Flow<FirebaseConnection> = callbackFlow {
        val db = database()
        var connected = false
        var offset: Long? = null
        val connectedRef = db.getReference(".info/connected")
        val offsetRef = db.getReference(".info/serverTimeOffset")
        // .info listeners alone do not prevent the SDK from idling its network connection.
        val keepAliveRef = db.getReference("sharedTrials/${UUID.randomUUID().toString().replace("-", "")}/_connection")
        val keepAliveListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) = Unit
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        val offsetListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                offset = snapshot.getValue(Long::class.java)
                trySend(FirebaseConnection(connected, offset))
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        val connectionListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                connected = snapshot.getValue(Boolean::class.java) == true
                offset = null
                if (connected) {
                    offsetRef.removeEventListener(offsetListener)
                    offsetRef.addValueEventListener(offsetListener)
                }
                trySend(FirebaseConnection(connected, offset))
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        keepAliveRef.addValueEventListener(keepAliveListener)
        connectedRef.addValueEventListener(connectionListener)
        awaitClose {
            keepAliveRef.removeEventListener(keepAliveListener)
            connectedRef.removeEventListener(connectionListener)
            offsetRef.removeEventListener(offsetListener)
        }
    }

    fun observe(code: String): Flow<SharedTrial?> = callbackFlow {
        requireValidCode(code)
        val reference = database().getReference("sharedTrials/$code")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val json = gson.toJson(snapshot.value)
                    trySend(if (snapshot.exists()) gson.fromJson(json, SharedTrial::class.java) else null)
                } catch (e: RuntimeException) {
                    close(SharedRequestException("Could not read the shared session.", e))
                }
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        reference.addValueEventListener(listener)
        awaitClose { reference.removeEventListener(listener) }
    }

    fun newCode(): String {
        val random = SecureRandom()
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        var code: String
        do {
            code = CharArray(8) { alphabet[random.nextInt(alphabet.length)] }.concatToString()
        } while (code.none { it in 'A'..'Z' } || code.none { it in '0'..'9' })
        return code
    }

    suspend fun create(code: String, trial: SharedTrial) {
        require(trial.athletes.isNotEmpty()) { "Add athletes to the time-trial start list first." }
        val next = trial.withParticipant(currentUserId())
        val (existing, etag) = getWithEtag(code)
        if (existing != null || !putIfUnchanged(code, etag, next)) throw SharedCodeCollisionException()
    }

    suspend fun read(code: String): SharedTrial? = getWithEtag(code).first

    suspend fun join(code: String, groupRace: Boolean = false) {
        val userId = currentUserId()
        repeat(5) {
            val (current, etag) = getWithEtag(code)
            val trial = current ?: throw SharedRequestException("Session not found. Check the code.")
            trial.requireRaceType(groupRace)
            if (trial.participants?.get(userId) == true) return
            if (putIfUnchanged(code, etag, trial.withParticipant(userId))) return
        }
        throw SharedRequestException("The session changed on another phone. Please try joining again.")
    }

    private fun currentUserId(): String = FirebaseAuth.getInstance(app()).currentUser?.uid
        ?: throw SharedRequestException("Not signed in to Firebase.")

    suspend fun act(code: String, action: SharedAction, athleteKey: String?, tapTime: Long, groupRace: Boolean = false) {
        repeat(5) {
            val (current, etag) = getWithEtag(code)
            val trial = current ?: throw SharedRequestException("Shared session no longer exists.")
            trial.requireRaceType(groupRace)
            val next = trial.applyAction(action, athleteKey, tapTime)
            if (putIfUnchanged(code, etag, next)) return
        }
        throw SharedRequestException("The race changed on another phone. Please try again.")
    }

    suspend fun delete(code: String) {
        val (_, etag) = getWithEtag(code)
        if (!putIfUnchanged(code, etag, null)) {
            throw SharedRequestException("The shared session changed. Please try deleting it again.")
        }
    }

    private suspend fun getWithEtag(code: String): Pair<SharedTrial?, String> {
        val response = request(code, "GET", headers = mapOf("X-Firebase-ETag" to "true"))
        if (response.status != 200) throw SharedRequestException("Firebase read failed (${response.status}).")
        val etag = response.etag ?: throw SharedRequestException("Firebase did not return a version for the session.")
        return gson.fromJson(response.body, SharedTrial::class.java) to etag
    }

    private suspend fun putIfUnchanged(code: String, etag: String, trial: SharedTrial?): Boolean {
        val response = request(code, "PUT", gson.toJson(trial), mapOf("if-match" to etag))
        if (response.status == 412) return false
        if (response.status !in 200..299) throw SharedRequestException("Firebase update failed (${response.status}).")
        return true
    }

    private data class Response(val status: Int, val body: String, val etag: String?)

    private suspend fun request(
        code: String,
        method: String,
        body: String? = null,
        headers: Map<String, String> = emptyMap(),
    ): Response = withContext(Dispatchers.IO) {
        requireValidCode(code)
        val user = FirebaseAuth.getInstance(app()).currentUser
            ?: throw SharedRequestException("Not signed in to Firebase.")
        val token = user.getIdToken(false).await().token
            ?: throw SharedRequestException("Could not authenticate with Firebase.")
        val databaseUrl = app().options.databaseUrl
            ?: throw SharedRequestException("Firebase Realtime Database URL is missing.")
        val url = URL("${databaseUrl.trimEnd('/')}/sharedTrials/$code.json?auth=${URLEncoder.encode(token, "UTF-8")}")
        require(url.protocol == "https") { "Firebase database must use HTTPS." }
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.instanceFollowRedirects = false
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            Response(status, stream?.bufferedReader()?.use { it.readText() }.orEmpty(), connection.getHeaderField("ETag"))
        } catch (_: java.io.IOException) {
            throw SharedRequestException(
                "Connection lost. The action may have reached Firebase; reconnect and check the race before retrying.",
            )
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        fun normalizeCode(input: String): String {
            val trimmed = input.trim()
            return if (trimmed.length == 32) trimmed.lowercase(Locale.ROOT) else trimmed.uppercase(Locale.ROOT)
        }

        fun requireValidCode(code: String) {
            require(code.matches(Regex("[A-Z0-9]{8}")) || code.matches(Regex("[0-9a-f]{32}"))) {
                "Enter a valid 8-character session code, or a previous 32-character code."
            }
        }
    }
}
