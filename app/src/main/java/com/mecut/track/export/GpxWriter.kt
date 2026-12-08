package com.mecut.track.export

import com.mecut.track.domain.TrackPoint
import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Writes GPX 1.1, importable into Strava, Garmin Connect, Komoot and others. */
object GpxWriter {
    fun write(out: Writer, name: String, type: String, points: List<TrackPoint>) {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        out.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        out.appendLine("""<gpx version="1.1" creator="Jejak" xmlns="http://www.topografix.com/GPX/1/1">""")
        out.appendLine("  <trk><name>${escape(name)}</name><type>${escape(type)}</type>")
        points.groupBy { it.segment }.values.forEach { seg ->
            out.appendLine("    <trkseg>")
            seg.forEach { p ->
                out.append("      <trkpt lat=\"${"%.7f".format(Locale.US, p.lat)}\" lon=\"${"%.7f".format(Locale.US, p.lon)}\">")
                p.altitude?.let { out.append("<ele>${"%.1f".format(Locale.US, it)}</ele>") }
                out.appendLine("<time>${iso.format(Date(p.time))}</time></trkpt>")
            }
            out.appendLine("    </trkseg>")
        }
        out.appendLine("  </trk>")
        out.appendLine("</gpx>")
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
