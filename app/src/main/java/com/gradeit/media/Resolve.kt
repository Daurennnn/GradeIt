package com.gradeit

import android.content.Context
import android.net.Uri
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * A package for DaVinci Resolve on a computer: the original clips, one 33-point LUT per clip holding its grade, a timeline (FCPXML) and a Lua script that
 * builds the project. Resolve's own project files (.drp) have no published format, so the project is made inside Resolve instead. Lua, not Python,
 * because the free Resolve stopped running Python scripts in 21.1.
 */
object Resolve {
    /** A clip as it appears in the package. */
    private class Item(val clip: Clip, val media: String, val lut: String, val rate: Pair<Long, Long>, val first: Long, val frames: Long)

    /** Writes the package for [clips] into one .zip and returns it. */
    fun run(ctx: Context, clips: List<Clip>, out: Output, cancel: Cancel, progress: (Float) -> Unit): Uri {
        val title = safe(clips.first().name.substringBeforeLast('.')) + if (clips.size > 1) "_and_${clips.size - 1}_more" else ""
        val used = HashSet<String>()
        val items = clips.map { c ->
            val dot = c.name.lastIndexOf('.'); val stem = safe(if (dot > 0) c.name.substring(0, dot) else c.name); val ext = if (dot > 0) c.name.substring(dot) else if (c.video) ".mp4" else ".jpg"
            var n = stem; var i = 2; while (!used.add(n.lowercase())) n = "${stem}_${i++}"
            val rate = rate(if (c.video) c.fps else 25f)
            fun frame(us: Long) = (us * rate.first / (rate.second * 1e6)).roundToLong()
            val first = if (c.video) frame(c.inUs) else 0; val frames = if (c.video) max(1, frame(c.end) - first) else 125L          // a photo stays 5 seconds
            Item(c, n + safe(ext), "$n.cube", rate, first, frames)
        }
        return out.file("${title}_Resolve.zip", "application/zip") { fd ->
            ZipOutputStream(FileOutputStream(fd.fileDescriptor).buffered(1 shl 18)).use { z ->
                z.setLevel(0)          // video and photos don't get smaller
                fun entry(name: String, write: () -> Unit) { z.putNextEntry(ZipEntry("GradeIt_Resolve/$name")); write(); z.closeEntry() }
                fun text(name: String, t: String) = entry(name) { z.write(t.toByteArray()) }
                text("README.txt", readme(items)); text("timeline.fcpxml", fcpxml(title, items)); text("build_project.lua", lua(title, items))
                items.forEachIndexed { i, it ->
                    cancel.check(); val c = it.clip
                    text("luts/${it.lut}", Luts.text(it.media, 33, Exporter.lut(ctx, c, 33)))
                    entry("media/${it.media}") {
                        val total = runCatching { ctx.contentResolver.openFileDescriptor(c.uri, "r")!!.use { f -> f.statSize } }.getOrDefault(-1L)
                        ctx.contentResolver.openInputStream(c.uri)!!.use { s -> val b = ByteArray(1 shl 18); var done = 0L
                            while (true) { cancel.check(); val k = s.read(b); if (k < 0) break; z.write(b, 0, k); done += k; if (total > 0) progress((i + done.toFloat() / total) / items.size) } }
                    }
                    progress((i + 1f) / items.size)
                }
            }
        }.first
    }

    /** Only characters that are safe in file names on every computer and in the script. */
    private fun safe(s: String) = s.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").ifBlank { "clip" }

    /** Frame rate as frames per seconds: 29.97 becomes 30000/1001. */
    private fun rate(fps: Float): Pair<Long, Long> { val f = if (fps > 0) fps else 30f
        for (n in longArrayOf(24000, 30000, 60000, 120000)) if (kotlin.math.abs(f - n / 1001f) < .008f) return n to 1001L
        return max(1L, (f * 100).roundToLong()) to 100L }

    private fun fcpxml(title: String, items: List<Item>): String {
        fun time(frames: Long, r: Pair<Long, Long>) = "${frames * r.second}/${r.first}s"
        fun size(c: Clip) = "width=\"${c.w}\" height=\"${c.h}\""
        val main = (items.firstOrNull { it.clip.video } ?: items.first())
        val res = StringBuilder(); val spine = StringBuilder(); var at = 0L
        res.append("    <format id=\"seq\" frameDuration=\"${time(1, main.rate)}\" ${size(main.clip)}/>\n")
        items.forEachIndexed { i, it ->
            val c = it.clip; val whole = if (c.video) max(it.first + it.frames, (c.us * it.rate.first / (it.rate.second * 1e6)).roundToLong()) else 0L
            res.append("    <format id=\"f$i\"" + (if (c.video) " frameDuration=\"${time(1, it.rate)}\"" else "") + " ${size(c)}/>\n")
            res.append("    <asset id=\"a$i\" name=\"${it.media}\" start=\"0s\" duration=\"${time(whole, it.rate)}\" hasVideo=\"1\"" + (if (c.audio) " hasAudio=\"1\"" else "") + " format=\"f$i\">\n")
            res.append("      <media-rep kind=\"original-media\" src=\"file:./media/${Uri.encode(it.media)}\"/>\n    </asset>\n")
            // where it sits on the timeline is counted in the timeline's frames
            val len = max(1L, (it.frames.toDouble() * it.rate.second * main.rate.first / (it.rate.first * main.rate.second)).roundToLong())
            spine.append("        <${if (c.video) "asset-clip" else "video"} ref=\"a$i\" name=\"${it.media}\" offset=\"${time(at, main.rate)}\" start=\"${time(it.first, it.rate)}\" duration=\"${time(len, main.rate)}\"/>\n"); at += len
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!DOCTYPE fcpxml>\n<fcpxml version=\"1.9\">\n  <resources>\n$res  </resources>\n  <library>\n    <event name=\"GradeIt\">\n      <project name=\"$title\">\n" +
            "        <sequence format=\"seq\" duration=\"${time(at, main.rate)}\">\n        <spine>\n$spine        </spine>\n        </sequence>\n      </project>\n    </event>\n  </library>\n</fcpxml>\n"
    }

    private fun lua(title: String, items: List<Item>): String {
        val main = (items.firstOrNull { it.clip.video } ?: items.first())
        val list = items.joinToString("\n") { "  { media = \"${it.media}\", lut = \"${it.lut}\", video = ${it.clip.video}, first = ${it.first}, frames = ${it.frames} }," }
        val fps = main.rate.first.toDouble() / main.rate.second
        return """-- GradeIt: builds a DaVinci Resolve project from this folder.
-- Open Resolve, then Workspace > Console, press "Lua", and drag this file into the console.
local name = "$title"
local width, height, fps = ${main.clip.w}, ${main.clip.h}, "${if (main.rate.second == 1001L) String.format(java.util.Locale.US, "%.3f", fps) else String.format(java.util.Locale.US, "%.2f", fps).trimEnd('0').trimEnd('.')}"
local clips = {
$list
}
""" + BUILD
    }

    /** The part of the script that is the same for every package. */
    private const val BUILD = """
local windows = package.config:sub(1, 1) == "\\"
local slash = windows and "\\" or "/"
local app = resolve or Resolve()

-- the folder this file is in; when Resolve doesn't tell, it is asked for
local function folder()
  local info = debug and debug.getinfo and debug.getinfo(1, "S")
  local dir = info and info.source:match("^@(.*[/\\])")
  if not dir then
    local f = fu or fusion or app:Fusion()
    dir = f:RequestDir()
  end
  if dir and not dir:match("[/\\]$") then dir = dir .. slash end
  return dir
end

local dir = folder()
if not dir then print("GradeIt: no folder chosen."); return end

-- copies a LUT into Resolve's LUT folder, where Resolve finds it
local function install(file)
  local to = "/opt/resolve/LUT/"
  if windows then to = os.getenv("PROGRAMDATA") .. "\\Blackmagic Design\\DaVinci Resolve\\Support\\LUT\\"
  else
    local mac = "/Library/Application Support/Blackmagic Design/DaVinci Resolve/LUT/"
    local probe = io.open("/Applications/DaVinci Resolve/DaVinci Resolve.app/Contents/Info.plist", "r")
    if probe then probe:close(); to = mac end
  end
  local from = io.open(dir .. "luts" .. slash .. file, "rb")
  if not from then return nil end
  local data = from:read("*a"); from:close()
  local out = io.open(to .. "GradeIt_" .. file, "wb")
  if not out then return nil end
  out:write(data); out:close()
  return "GradeIt_" .. file
end

local manager = app:GetProjectManager()
local project = manager:CreateProject(name)
local n = 2
while not project and n < 20 do project = manager:CreateProject(name .. " " .. n); n = n + 1 end
if not project then print("GradeIt: the project could not be created."); return end
project:SetSetting("timelineResolutionWidth", tostring(width))
project:SetSetting("timelineResolutionHeight", tostring(height))
project:SetSetting("timelineFrameRate", fps)
local pool = project:GetMediaPool()

local installed = {}
for i, c in ipairs(clips) do installed[i] = install(c.lut) end
project:RefreshLUTList()

local timeline = pool:CreateEmptyTimeline(name)
if not timeline then print("GradeIt: the timeline could not be created."); return end
local failed = {}
for i, c in ipairs(clips) do
  local media = pool:ImportMedia({ dir .. "media" .. slash .. c.media })
  local added
  if media and media[1] then
    local part = { mediaPoolItem = media[1] }
    if c.video then part.startFrame = c.first; part.endFrame = c.first + c.frames - 1 end
    added = pool:AppendToTimeline({ part })
  end
  local item = added and added[1]
  local done = false
  if item then
    local path = installed[i] or (dir .. "luts" .. slash .. c.lut)
    if item.SetLUT then done = item:SetLUT(1, path) end
    if not done and item.GetNodeGraph then local graph = item:GetNodeGraph(); if graph then done = graph:SetLUT(1, path) end end
  end
  if not item then failed[#failed + 1] = c.media .. " was not imported"
  elseif not done then failed[#failed + 1] = c.media .. ": set luts/" .. c.lut .. " on node 1 by hand" end
end
app:OpenPage("color")
if #failed == 0 then print("GradeIt: done, " .. #clips .. " clip(s) with their grade.")
else print("GradeIt: finished, but:"); for _, f in ipairs(failed) do print("  " .. f) end end
"""

    private fun readme(items: List<Item>): String {
        val framed = items.filter { !it.clip.geo.plain }.map { it.media }
        return """GradeIt package for DaVinci Resolve
===================================

Unzip this folder on the computer first.

WITH THE SCRIPT (builds the project by itself)
1. Open DaVinci Resolve.
2. Workspace > Console, then press "Lua".
3. Drag build_project.lua into the console window.
   If it asks for a folder, choose this GradeIt_Resolve folder.

BY HAND (if the script does not run)
1. New project. Drag the media folder into the Media Pool.
2. File > Import > Timeline, pick timeline.fcpxml, and untick "Automatically import source clips".
3. On the Color page, for each clip: copy its .cube from luts into Resolve's LUT folder
   (Project Settings > Color Management > Open LUT Folder), press Update Lists, then right-click node 1 > LUT.

WHAT COMES ACROSS
- Your original files, the In and Out points, and the order you picked the clips in.
- The colour grade of each clip, as one 33-point LUT. Leave the project's colour management at DaVinci YRGB,
  because the LUT expects the file's own values and already includes your Input setting.

WHAT DOES NOT
- Nodes as separate nodes: they are all inside the one LUT.
- Masks, tracking, blur, sharpening, noise reduction, grain, glow and halation: a LUT can't hold them.
- Animated values: the LUT is taken at the start of the clip.
- Crop, rotation and mirroring.${if (framed.isEmpty()) "" else " Redo it for: " + framed.joinToString()}
- RAW (DNG) photos: Resolve develops them its own way, so the LUT will not look the same.
"""
    }
}
