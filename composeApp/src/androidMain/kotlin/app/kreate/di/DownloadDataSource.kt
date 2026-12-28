package app.kreate.di

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import co.touchlab.kermit.Logger
import com.metrolist.music.utils.YTPlayerUtils
import com.metrolist.music.utils.cipher.CipherDeobfuscator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.io.InterruptedIOException


/**
 * Gives downloads the same recovery playback has in
 * [app.kreate.android.service.player.ExoPlayerListener]: when YouTube rejects a stream url
 * (403/410), [onRejected] discards it and the song is resolved again, which falls through
 * to another client. Without this every retry requested the same rejected url.
 *
 * Other errors are always thrown as [IOException], because the download manager
 * only retries those and gives up right away on anything else.
 */
@OptIn(UnstableApi::class)
class DownloadDataSource(
    private val upstream: DataSource,
    private val onRejected: (songId: String) -> Unit
): DataSource by upstream {

    // Java default method, not covered by delegation
    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun open( dataSpec: DataSpec ): Long {
        var attempt = 0
        while( true ) {
            try {
                return upstream.open( dataSpec )
            } catch( e: Exception ) {
                runCatching { upstream.close() }

                val songId = dataSpec.key
                if( songId == null || !isRejected( e ) || attempt++ >= MAX_REJECTED_RETRIES )
                    throw asIOException( e )

                onRejected( songId )
            }
        }
    }

    private fun isRejected( e: Exception ): Boolean =
        e is HttpDataSource.InvalidResponseCodeException && (e.responseCode == 403 || e.responseCode == 410)

    private fun asIOException( e: Exception ): IOException =
        when( e ) {
            is IOException              -> e
            is InterruptedException,
            is CancellationException    -> InterruptedIOException( e.message ).apply { initCause( e ) }
            else                        -> IOException( e.message, e )
        }

    class Factory( private val upstream: DataSource.Factory ): DataSource.Factory {

        override fun createDataSource(): DataSource =
            DownloadDataSource( upstream.createDataSource(), ::discardRejectedStream )
    }

    companion object {

        const val MAX_REJECTED_RETRIES = 3
    }
}

private fun discardRejectedStream( songId: String ) {
    Logger.withTag( "dataspec" ).w { "Download of $songId was rejected, trying another client" }

    YTPlayerUtils.markWebRemixFailed( songId )
    clearCachedStreamUrlOf( songId )

    try {
        runBlocking {
            // Rate-limited, returns `true` when configs changed. In that case, the
            // rejection was caused by the old configs, main client gets another chance.
            if( CipherDeobfuscator.isInitialized() && CipherDeobfuscator.onStreamRejected() )
                YTPlayerUtils.clearWebRemixFailures()
        }
    } catch( e: InterruptedException ) {
        // Download was cancelled
        throw InterruptedIOException( e.message )
    } catch( e: Exception ) {
        Logger.withTag( "dataspec" ).e( "Failed to refresh player configs", e )
    }
}
