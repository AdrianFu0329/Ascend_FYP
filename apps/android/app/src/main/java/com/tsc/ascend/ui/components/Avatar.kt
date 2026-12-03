package com.tsc.ascend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.tsc.ascend.R
import com.tsc.ascend.ui.theme.Card

/** A round profile picture, with the default picture while loading or when there is none. */
@Composable
fun Avatar(url: String?, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val fallback = painterResource(R.drawable.default_profile_image)
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        placeholder = fallback,
        error = fallback,
        fallback = fallback,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(CircleShape).background(Card),
    )
}
