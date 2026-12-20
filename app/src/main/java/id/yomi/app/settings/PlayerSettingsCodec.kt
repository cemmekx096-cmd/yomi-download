// app/src/main/java/id/yomi/app/settings/PlayerSettingsCodec.kt
package id.yomi.app.settings

import id.yomi.app.contract.DoubleTapAction
import id.yomi.app.contract.NetSpeedPosition
import id.yomi.app.contract.PlayerOrientation
import id.yomi.app.contract.PlayerSettings
import id.yomi.app.contract.SubtitleEdge
import id.yomi.app.contract.SubtitleFont
import id.yomi.app.contract.SubtitleStyle

/** Pengaturan pemutar (termasuk gaya subtitle) <-> peta teks. */
internal object PlayerSettingsCodec {

    fun encode(s: PlayerSettings, w: KvWriter) {
        w.put("player.markWatchedAtPercent", s.markWatchedAtPercent)
        w.put("player.saveWatchPosition", s.saveWatchPosition)
        w.put("player.orientation", s.orientation)
        w.put("player.autoPlayNext", s.autoPlayNext)
        w.put("player.rememberBrightness", s.rememberBrightness)
        w.put("player.rememberVolume", s.rememberVolume)
        w.put("player.preciseSeek", s.preciseSeek)
        w.put("player.pitchCorrection", s.pitchCorrection)
        w.put("player.drawIntoCutout", s.drawIntoCutout)
        w.put("player.hideControlsOnOpen", s.hideControlsOnOpen)
        w.put("player.volumeAsPercent", s.volumeAsPercent)
        w.put("player.statusBarWithControls", s.statusBarWithControls)
        w.put("player.reduceAnimations", s.reduceAnimations)
        w.put("player.controlsHideDelayMs", s.controlsHideDelayMs)
        w.put("player.panelOpacityPercent", s.panelOpacityPercent)
        w.put("player.showLoadingSpinner", s.showLoadingSpinner)
        w.put("player.netSpeedPosition", s.netSpeedPosition)
        w.put("player.skipSeconds", s.skipSeconds)
        w.put("player.netflixStyleSkip", s.netflixStyleSkip)
        w.put("player.skipButtonTimeoutSec", s.skipButtonTimeoutSec)
        w.put("player.pipEnabled", s.pipEnabled)
        w.put("player.autoPipOnLeave", s.autoPipOnLeave)
        w.put("player.gesturesEnabled", s.gesturesEnabled)
        w.put("player.swapVolumeBrightnessSides", s.swapVolumeBrightnessSides)
        w.put("player.horizontalSeekGesture", s.horizontalSeekGesture)
        w.put("player.showSeekBarWhileSeeking", s.showSeekBarWhileSeeking)
        w.put("player.doubleTapSeconds", s.doubleTapSeconds)
        w.put("player.doubleTapLeft", s.doubleTapLeft)
        w.put("player.doubleTapCenter", s.doubleTapCenter)
        w.put("player.doubleTapRight", s.doubleTapRight)
        w.putList("player.preferredSubtitleLanguages", s.preferredSubtitleLanguages)
        w.putList("player.preferredAudioLanguages", s.preferredAudioLanguages)
        encodeSubtitle(s.subtitleStyle, w)
        w.putString("player.externalPlayerPackage", s.externalPlayerPackage)
    }

    fun decode(r: KvReader): PlayerSettings {
        val d = PlayerSettings()
        return PlayerSettings(
            markWatchedAtPercent = r.int("player.markWatchedAtPercent", d.markWatchedAtPercent, 1..100),
            saveWatchPosition = r.bool("player.saveWatchPosition", d.saveWatchPosition),
            orientation = r.enum("player.orientation", PlayerOrientation.SENSOR_LANDSCAPE),
            autoPlayNext = r.bool("player.autoPlayNext", d.autoPlayNext),
            rememberBrightness = r.bool("player.rememberBrightness", d.rememberBrightness),
            rememberVolume = r.bool("player.rememberVolume", d.rememberVolume),
            preciseSeek = r.bool("player.preciseSeek", d.preciseSeek),
            pitchCorrection = r.bool("player.pitchCorrection", d.pitchCorrection),
            drawIntoCutout = r.bool("player.drawIntoCutout", d.drawIntoCutout),
            hideControlsOnOpen = r.bool("player.hideControlsOnOpen", d.hideControlsOnOpen),
            volumeAsPercent = r.bool("player.volumeAsPercent", d.volumeAsPercent),
            statusBarWithControls = r.bool("player.statusBarWithControls", d.statusBarWithControls),
            reduceAnimations = r.bool("player.reduceAnimations", d.reduceAnimations),
            controlsHideDelayMs = r.int("player.controlsHideDelayMs", d.controlsHideDelayMs, 1000..15_000),
            panelOpacityPercent = r.int("player.panelOpacityPercent", d.panelOpacityPercent, 0..100),
            showLoadingSpinner = r.bool("player.showLoadingSpinner", d.showLoadingSpinner),
            netSpeedPosition = r.enum("player.netSpeedPosition", NetSpeedPosition.TOP_RIGHT),
            skipSeconds = r.int("player.skipSeconds", d.skipSeconds, 1..600),
            netflixStyleSkip = r.bool("player.netflixStyleSkip", d.netflixStyleSkip),
            skipButtonTimeoutSec = r.int("player.skipButtonTimeoutSec", d.skipButtonTimeoutSec, 1..30),
            pipEnabled = r.bool("player.pipEnabled", d.pipEnabled),
            autoPipOnLeave = r.bool("player.autoPipOnLeave", d.autoPipOnLeave),
            gesturesEnabled = r.bool("player.gesturesEnabled", d.gesturesEnabled),
            swapVolumeBrightnessSides = r.bool("player.swapVolumeBrightnessSides", d.swapVolumeBrightnessSides),
            horizontalSeekGesture = r.bool("player.horizontalSeekGesture", d.horizontalSeekGesture),
            showSeekBarWhileSeeking = r.bool("player.showSeekBarWhileSeeking", d.showSeekBarWhileSeeking),
            doubleTapSeconds = r.int("player.doubleTapSeconds", d.doubleTapSeconds, 1..120),
            doubleTapLeft = r.enum("player.doubleTapLeft", DoubleTapAction.SEEK),
            doubleTapCenter = r.enum("player.doubleTapCenter", DoubleTapAction.PLAY_PAUSE),
            doubleTapRight = r.enum("player.doubleTapRight", DoubleTapAction.SEEK),
            preferredSubtitleLanguages = r.list("player.preferredSubtitleLanguages", d.preferredSubtitleLanguages),
            preferredAudioLanguages = r.list("player.preferredAudioLanguages", d.preferredAudioLanguages),
            subtitleStyle = decodeSubtitle(r),
            externalPlayerPackage = r.stringOrNull("player.externalPlayerPackage", d.externalPlayerPackage),
        )
    }

    private fun encodeSubtitle(s: SubtitleStyle, w: KvWriter) {
        w.put("subtitle.textSizeFraction", s.textSizeFraction)
        w.put("subtitle.bold", s.bold)
        w.put("subtitle.italic", s.italic)
        w.put("subtitle.font", s.font)
        w.put("subtitle.textColorArgb", s.textColorArgb)
        w.put("subtitle.backgroundColorArgb", s.backgroundColorArgb)
        w.put("subtitle.edge", s.edge)
        w.put("subtitle.edgeColorArgb", s.edgeColorArgb)
        w.put("subtitle.bottomPaddingFraction", s.bottomPaddingFraction)
    }

    private fun decodeSubtitle(r: KvReader): SubtitleStyle {
        val d = SubtitleStyle()
        return SubtitleStyle(
            textSizeFraction = r.float("subtitle.textSizeFraction", d.textSizeFraction, 0.02f, 0.2f),
            bold = r.bool("subtitle.bold", d.bold),
            italic = r.bool("subtitle.italic", d.italic),
            font = r.enum("subtitle.font", SubtitleFont.SANS_SERIF),
            textColorArgb = r.long("subtitle.textColorArgb", d.textColorArgb),
            backgroundColorArgb = r.long("subtitle.backgroundColorArgb", d.backgroundColorArgb),
            edge = r.enum("subtitle.edge", SubtitleEdge.OUTLINE),
            edgeColorArgb = r.long("subtitle.edgeColorArgb", d.edgeColorArgb),
            bottomPaddingFraction = r.float("subtitle.bottomPaddingFraction", d.bottomPaddingFraction, 0f, 0.4f),
        )
    }
}
