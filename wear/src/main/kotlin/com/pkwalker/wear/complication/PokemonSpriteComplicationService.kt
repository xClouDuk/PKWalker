package com.pkwalker.wear.complication

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PhotoImageComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.graphics.PixelSpriteRenderer
import com.pkwalker.wear.ui.MainActivity

class PokemonSpriteComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val repo = WearSessionRepository(applicationContext)
        val session = repo.currentSession()
        val partner = session.activePokemon
        val bmp = PixelSpriteRenderer.renderPokemonBitmap(
            context = applicationContext,
            pokemon = partner,
            theme = session.theme,
            mood = session.mood,
            outputSizePx = 160,
            ambientMode = false,
            showMoodBadge = false
        )
        val ambientBmp = PixelSpriteRenderer.renderPokemonBitmap(
            context = applicationContext,
            pokemon = partner,
            theme = session.theme,
            mood = session.mood,
            outputSizePx = 160,
            ambientMode = true,
            showMoodBadge = false
        )
        val icon = Icon.createWithBitmap(bmp)
        val ambientIcon = Icon.createWithBitmap(ambientBmp)
        val desc = PlainComplicationText.Builder(
            partner?.let { "${it.nickname} Lv.${it.level}" } ?: "Empty PKWalker"
        ).build()

        val tapAction = PendingIntent.getActivity(
            applicationContext,
            101,
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return when (request.complicationType) {
            ComplicationType.PHOTO_IMAGE -> PhotoImageComplicationData.Builder(
                photoImage = icon,
                contentDescription = desc
            ).setTapAction(tapAction).build()

            else -> SmallImageComplicationData.Builder(
                smallImage = SmallImage.Builder(icon, SmallImageType.ICON)
                    .setAmbientImage(ambientIcon)
                    .build(),
                contentDescription = desc
            ).setTapAction(tapAction).build()
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData {
        val previewMon = NationalDexCatalog.createPokemon(25, level = 10)
        val bmp = PixelSpriteRenderer.renderPokemonBitmap(
            context = applicationContext,
            pokemon = previewMon,
            theme = DisplayTheme.FULL_COLOR,
            outputSizePx = 160,
            showMoodBadge = false
        )
        val icon = Icon.createWithBitmap(bmp)
        val desc = PlainComplicationText.Builder("Pikachu Lv.10").build()
        return if (type == ComplicationType.PHOTO_IMAGE) {
            PhotoImageComplicationData.Builder(icon, desc).build()
        } else {
            SmallImageComplicationData.Builder(
                SmallImage.Builder(icon, SmallImageType.ICON).build(),
                desc
            ).build()
        }
    }
}
