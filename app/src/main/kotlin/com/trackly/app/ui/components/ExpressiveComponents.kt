package com.trackly.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.trackly.app.R
import com.trackly.app.model.AudioFormat
import com.trackly.app.ui.descriptionRes

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePolygonBadge(
  icon: ImageVector,
  modifier: Modifier = Modifier,
  size: Dp = 52.dp,
  iconSize: Dp = 26.dp,
  containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
  shape: Shape = MaterialShapes.Cookie9Sided.toShape(),
) {
  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .background(containerColor),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
fun TrackArtwork(
  coverUrl: String?,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  size: Dp = 56.dp,
  shape: Shape = RoundedCornerShape(16.dp),
  placeholderIcon: ImageVector = Icons.Rounded.MusicNote,
) {
  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .background(MaterialTheme.colorScheme.secondaryContainer),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = placeholderIcon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
      modifier = Modifier.size(size * 0.45f),
    )
    if (!coverUrl.isNullOrBlank()) {
      AsyncImage(
        model = coverUrl,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveFormatSplitButton(
  primaryLabel: String,
  selectedFormat: AudioFormat,
  onPrimaryDownload: () -> Unit,
  onFormatDownload: (AudioFormat) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    SplitButtonLayout(
      leadingButton = {
        SplitButtonDefaults.LeadingButton(
          onClick = onPrimaryDownload,
          enabled = enabled,
        ) {
          Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = null,
            modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
          )
          Spacer(Modifier.size(ButtonDefaults.IconSpacing))
          Text(
            text = primaryLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      },
      trailingButton = {
        SplitButtonDefaults.TrailingButton(
          checked = menuExpanded,
          onCheckedChange = { menuExpanded = it },
          enabled = enabled,
        ) {
          val rotation by animateFloatAsState(
            targetValue = if (menuExpanded) 180f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "split_chevron",
          )
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(R.string.choose_quick_format_cd),
            modifier = Modifier
              .size(SplitButtonDefaults.TrailingIconSize)
              .graphicsLayer { rotationZ = rotation },
          )
        }
      },
    )

    DropdownMenu(
      expanded = menuExpanded,
      onDismissRequest = { menuExpanded = false },
      shape = MaterialTheme.shapes.medium,
    ) {
      AudioFormat.entries.forEach { format ->
        val isCurrent = format == selectedFormat
        DropdownMenuItem(
          text = {
            Column {
              Text(
                text = stringResource(R.string.download_in_format, format.label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
              )
              Text(
                text = stringResource(format.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
          leadingIcon = {
            Icon(
              imageVector = if (isCurrent) Icons.Rounded.Check else Icons.Rounded.Album,
              contentDescription = null,
              tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          onClick = {
            menuExpanded = false
            onFormatDownload(format)
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveConnectedToggleRow(
  options: List<T>,
  selected: T,
  labelFor: (T) -> String,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    options.forEachIndexed { index, item ->
      val isChecked = item == selected
      val shapes = when {
        options.size == 1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
      }
      ToggleButton(
        checked = isChecked,
        onCheckedChange = { checked -> if (checked) onSelect(item) },
        shapes = shapes,
        modifier = Modifier
          .weight(1f)
          .semantics { role = Role.RadioButton },
      ) {
        Text(
          text = labelFor(item),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          style = MaterialTheme.typography.labelMedium,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingCard(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 18.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ContainedLoadingIndicator(
        modifier = Modifier.size(48.dp),
      )
      Spacer(Modifier.width(16.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveEmptyHero(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  shape: Shape = MaterialShapes.Clover4Leaf.toShape(),
  action: (@Composable () -> Unit)? = null,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    ExpressivePolygonBadge(
      icon = icon,
      size = 84.dp,
      iconSize = 38.dp,
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      shape = shape,
    )
    Text(
      text = title,
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (action != null) {
      action()
    }
  }
}

@Composable
fun ExpressivePillBadge(
  text: String,
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = containerColor,
    contentColor = contentColor,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}
