package io.github.sevgjan.musicbox

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec

/** Tells the Tool Manager what to show for this tool in the browser. */
@EntryPoint
object ToolEntryPoint : LightEntryPoint {
    override fun getToolManagerManifest() = ClientToolManifest(
        title = "Music Box",
        roots = listOf(
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Exports",
                    path = "musicbox",
                    headerText = "Each strip you export is saved here as a WAV. Download them for a ringtone or to keep.",
                ),
            ),
        ),
    )
}
