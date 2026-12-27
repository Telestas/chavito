package cu.chavito.updates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

internal data class AppRelease(val tag: String, val url: String)

internal object ReleaseVersions {
    private val pattern = Regex("^v?([0-9]+)\\.([0-9]+)\\.([0-9]+)(?:[-.]([0-9A-Za-z.-]+))?$")
    private data class Version(val numbers: List<Int>, val suffix: String?)
    private fun parse(value: String): Version? {
        val match = pattern.matchEntire(value) ?: return null
        val numbers = (1..3).map { match.groupValues[it].toIntOrNull() ?: return null }
        val suffix = match.groupValues[4].ifEmpty { null }
        if (suffix != null && suffix.split('.', '-').any { it.isEmpty() }) return null
        return Version(numbers, suffix)
    }
    fun compare(left: String, right: String): Int? {
        val a = parse(left) ?: return null
        val b = parse(right) ?: return null
        for (i in 0..2) if (a.numbers[i] != b.numbers[i]) return a.numbers[i].compareTo(b.numbers[i])
        if (a.suffix == null || b.suffix == null) return when { a.suffix == b.suffix -> 0; a.suffix == null -> 1; else -> -1 }
        val aa = a.suffix.split('.', '-')
        val bb = b.suffix.split('.', '-')
        for (i in 0 until minOf(aa.size, bb.size)) {
            val x = aa[i].toLongOrNull(); val y = bb[i].toLongOrNull()
            val comparison = when { x != null && y != null -> x.compareTo(y); x != null -> -1; y != null -> 1; else -> aa[i].compareTo(bb[i]) }
            if (comparison != 0) return comparison
        }
        return aa.size.compareTo(bb.size)
    }
    fun valid(value: String) = parse(value) != null
}

internal sealed interface UpdateState {
    data object Loading : UpdateState
    data class Ready(val release: AppRelease, val newer: Boolean?) : UpdateState
    data object Failed : UpdateState
}

internal class AppUpdateViewModel(private val installedVersion: String) : ViewModel() {
    private val mutable = MutableStateFlow<UpdateState>(UpdateState.Loading)
    val state = mutable.asStateFlow()
    private var checking = false

    init { check() }
    fun check() {
        if (checking) return
        checking = true
        mutable.value = UpdateState.Loading
        viewModelScope.launch {
            try {
                val release = withContext(Dispatchers.IO) { fetch() }
                mutable.value = UpdateState.Ready(release, ReleaseVersions.compare(release.tag, installedVersion)?.let { it > 0 })
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { mutable.value = UpdateState.Failed }
            finally { checking = false }
        }
    }
    private fun fetch(): AppRelease {
        val connection = URL("https://api.github.com/repos/Telestas/chavito/releases?per_page=100").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Chavito-Android")
            if (connection.responseCode != 200) error("Release unavailable")
            val text = connection.inputStream.bufferedReader().use { reader ->
                val out = StringBuilder()
                val buffer = CharArray(8192)
                while (out.length <= 1_000_000) {
                    val read = reader.read(buffer, 0, minOf(buffer.size, 1_000_001 - out.length))
                    if (read < 0) break
                    out.append(buffer, 0, read)
                }
                out.toString()
            }
            require(text.length <= 1_000_000)
            val list = JSONArray(text)
            val releases = (0 until list.length()).mapNotNull { i ->
                val item = list.optJSONObject(i) ?: return@mapNotNull null
                val tag = item.optString("tag_name")
                if (item.optBoolean("draft") || !tag.startsWith("v") || !ReleaseVersions.valid(tag)) return@mapNotNull null
                val assets = item.optJSONArray("assets") ?: return@mapNotNull null
                val expected = "https://github.com/Telestas/chavito/releases/download/$tag/chavito.apk"
                if ((0 until assets.length()).none { n -> assets.optJSONObject(n)?.optString("browser_download_url") == expected }) return@mapNotNull null
                AppRelease(tag, expected)
            }
            return releases.maxWithOrNull { a, b -> ReleaseVersions.compare(a.tag, b.tag) ?: 0 } ?: error("No releases")
        } finally { connection.disconnect() }
    }
}
