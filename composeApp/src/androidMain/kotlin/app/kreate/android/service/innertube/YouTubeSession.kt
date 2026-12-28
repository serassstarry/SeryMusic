package app.kreate.android.service.innertube

import app.kreate.android.Preferences
import co.touchlab.kermit.Logger
import com.metrolist.innertube.YouTube
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.knighthat.innertube.Constants


/** Keeps the session used to resolve streams ([YouTube]) in line with the account in [Preferences]. */
object YouTubeSession {

    private val visitorLock = Mutex()

    /**
     * Must be called at start and whenever user logs in or out.
     *
     * Preferences are never `null`, but [YouTube] takes any non-null value as a real one: a blank
     * cookie counted as being logged in, and the default visitor id, which is a constant shared by every
     * install without an account, kept [ensureVisitorData] from getting a valid one.
     */
    fun sync() {
        YouTube.cookie = Preferences.YOUTUBE_COOKIES.value.takeIf( String::isNotBlank )
        YouTube.dataSyncId = Preferences.YOUTUBE_SYNC_ID.value.takeIf( String::isNotBlank )
        YouTube.visitorData = Preferences.YOUTUBE_VISITOR_DATA
                                         .value
                                         .takeIf { it.isNotBlank() && it != Constants.CHROME_WINDOWS_VISITOR_DATA }
    }

    /** Parallel downloads must share one id, PoToken generator is rebuilt every time it changes */
    suspend fun ensureVisitorData() = visitorLock.withLock {
        if( YouTube.visitorData != null ) return@withLock

        YouTube.visitorData()
               .onSuccess {
                   YouTube.visitorData = it
                   Logger.d( "YouTubeSession" ) { "Fetched visitorData" }
               }
               .onFailure { err ->
                   Logger.e( err, "YouTubeSession" ) { "Failed to fetch visitorData" }
                   // Better than nothing
                   YouTube.visitorData = Constants.CHROME_WINDOWS_VISITOR_DATA
               }
    }
}
