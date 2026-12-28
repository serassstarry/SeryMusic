package app.kreate.di

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException


@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [34])
class DownloadDataSourceTest {

    private val spec = DataSpec.Builder().setUri( "abc" ).setKey( "abc" ).build()
    private val rejected = mutableListOf<String>()

    /** Throws [errors] one by one, then opens */
    private class FakeSource( vararg errors: Exception ): DataSource {
        val errors = errors.toMutableList()
        var opened = 0

        override fun open( dataSpec: DataSpec ): Long {
            opened++
            errors.removeFirstOrNull()?.let { throw it }
            return 42L
        }
        override fun read( buffer: ByteArray, offset: Int, length: Int ) = C.RESULT_END_OF_INPUT
        override fun addTransferListener( transferListener: TransferListener ) {}
        override fun getUri(): Uri? = null
        override fun close() {}
    }

    private fun http( code: Int ) =
        HttpDataSource.InvalidResponseCodeException( code, null, null, emptyMap(), spec, ByteArray(0) )

    @Test
    fun `resolves again when stream is rejected`() {
        val source = FakeSource( http(403), http(410) )
        assertEquals( 42L, DownloadDataSource( source, rejected::add ).open( spec ) )
        assertEquals( listOf("abc", "abc"), rejected )
    }

    @Test
    fun `gives up after a few rejections`() {
        val source = FakeSource( *Array(10) { http(403) } )
        assertThrows( HttpDataSource.InvalidResponseCodeException::class.java ) {
            DownloadDataSource( source, rejected::add ).open( spec )
        }
        assertEquals( DownloadDataSource.MAX_REJECTED_RETRIES + 1, source.opened )
    }

    @Test
    fun `other http errors are left to the download manager`() {
        val source = FakeSource( http(500) )
        assertThrows( IOException::class.java ) { DownloadDataSource( source, rejected::add ).open( spec ) }
        assertEquals( emptyList<String>(), rejected )
    }

    @Test
    fun `errors download manager wouldn't retry become IOException`() {
        val cause = IllegalStateException("resolver failed")
        val thrown = assertThrows( IOException::class.java ) {
            DownloadDataSource( FakeSource(cause), rejected::add ).open( spec )
        }
        assertSame( cause, thrown.cause )
    }
}
