@file:Suppress("NestedBlockDepth", "LongParameterList")

package atlas.d2.internal

import atlas.core.LinkStyle
import atlas.core.LinkType
import atlas.core.ProjectType
import atlas.core.internal.AtlasContext
import atlas.core.internal.IndentedStringBuilder
import atlas.core.internal.buildIndentedString
import atlas.core.internal.sortedByKeys
import atlas.d2.Direction
import atlas.d2.LayoutEngine
import atlas.d2.Location
import atlas.d2.Position
import java.io.Serializable as JSerializable
import kotlinx.serialization.Serializable as KSerializable

internal fun writeD2Classes(config: D2ClassesConfig): String = buildIndentedString {
  appendStyles(config)
  appendVars(config)

  appendLine("classes: {")
  indent {
    for (type in config.projectTypes) appendClass(type)
    for (type in config.linkTypes) appendLink(config, type)
    appendContainer(config)
    appendHidden()
  }
  appendLine("}")

  appendGlobs(config)
}

@KSerializable
public class D2ClassesConfig(
  public val animateLinks: Boolean? = null,
  public val center: Boolean? = null,
  public val darkThemeOverrides: Map<String, String> = emptyMap(),
  public val direction: Direction? = null,
  public val displayLinkLabels: Boolean? = null,
  public val globalProps: Map<String, String>? = null,
  public val groupGridColumns: Int? = null,
  public val groupGridGap: Int? = null,
  public val hierarchical: Boolean? = null,
  public val layoutEngine: LayoutEngine? = null,
  public val linkTypes: List<LinkType> = emptyList(),
  public val location: Location? = null,
  public val orthogonal: Boolean? = null,
  public val projectTypes: List<ProjectType> = emptyList(),
  public val pad: Int? = null,
  public val position: Position? = null,
  public val rootStyle: Map<String, String> = emptyMap(),
  public val sketch: Boolean? = null,
  public val themeOverrides: Map<String, String> = emptyMap(),
) : JSerializable

internal fun AtlasContext.toConfig() =
  D2ClassesConfig(
    animateLinks = d2.animateLinks.orNull,
    center = d2.center.orNull,
    darkThemeOverrides = d2.themeDarkOverrides.properties.getOrElse(mutableMapOf()),
    direction = d2.direction.orNull,
    displayLinkLabels = config.displayLinkLabels,
    globalProps = d2.globalProps.properties.orNull,
    groupGridColumns = d2.groupGridColumns.orNull,
    groupGridGap = d2.groupGridGap.orNull,
    hierarchical = d2.layoutEngine.tala.hierarchical,
    layoutEngine = d2.layoutEngine.layoutEngine.orNull,
    linkTypes = linkTypes,
    location = d2.groupLabelLocation.orNull,
    orthogonal = d2.layoutEngine.tala.orthogonal,
    projectTypes = projectTypes,
    pad = d2.pad.orNull,
    position = d2.groupLabelPosition.orNull,
    rootStyle = d2.rootStyle.properties.getOrElse(mutableMapOf()),
    sketch = d2.sketch.orNull,
    themeOverrides = d2.themeOverrides.properties.getOrElse(mutableMapOf()),
  )

internal const val CONTAINER_CLASS = "container"
internal const val HIDDEN_CLASS = "hidden"

internal val LinkType.classId
  get() = "link-$key"
internal val ProjectType.classId
  get() = "project-$key"

internal val LinkType.key: String
  get() = configuration.key
internal val ProjectType.key: String
  get() = name.key

private val String.key
  get() = this.filter { it.isLetter() || it.isDigit() }

private fun IndentedStringBuilder.appendClass(type: ProjectType) =
  with(type) {
    appendLine("$classId {")
    indent {
      val properties = mapOf("style.fill" to color) + type.properties(D2)
      properties.sortedByKeys().forEach { (key, value) ->
        appendLine("$key: ${d2Value(key, value)}")
      }
    }
    appendLine("}")
  }

private fun IndentedStringBuilder.appendLink(config: D2ClassesConfig, type: LinkType) {
  appendLine("${type.classId} {")
  indent {
    for ((key, value) in linkAttributes(config, type)) {
      appendLine("$key: ${d2Value(key, value)}")
    }
  }
  appendLine("}")
}

// Free text, so read literally rather than risk a quote or a `$` breaking the file
private fun d2Value(key: String, value: String?): String =
  if (value != null && key in FREE_TEXT_KEYS) value.d2Quoted() else "\"$value\""

private val FREE_TEXT_KEYS = setOf("label", "tooltip")

private fun linkAttributes(config: D2ClassesConfig, link: LinkType): List<Pair<String, String>> {
  val attrs = mutableMapOf<String, String>()
  link.color?.let { attrs["style.stroke"] = it }

  val style = link.style
  when (style) {
    Dashed -> attrs["style.stroke-dash"] = "4"
    Dotted -> attrs["style.stroke-dash"] = "2"
    Invisible -> attrs["style.opacity"] = "0"
    // D2 0.11 thinned the default stroke from 2 to 1.5, so this keeps bold links in proportion
    Bold -> attrs["style.stroke-width"] = "2.5"
    // D2 has no tapered links, so they're drawn like any other solid one
    Solid,
    Tapered,
    null -> Unit
  }

  if (config.animateLinks == true && style in ANIMATABLE_LINK_TYPES) {
    attrs["style.animated"] = "true"
  }

  if (config.displayLinkLabels == true) {
    attrs["label"] = link.displayName
  }

  attrs.putAll(link.properties(D2))

  return attrs.sortedByKeys()
}

private fun IndentedStringBuilder.appendContainer(config: D2ClassesConfig) {
  appendLine("$CONTAINER_CLASS {")
  indent {
    appendGroupLabelSpecifier(config)
    appendGroupGrid(config)
  }
  appendLine("}")
}

private fun IndentedStringBuilder.appendGroupGrid(config: D2ClassesConfig) =
  with(config) {
    val columns = groupGridColumns ?: return@with
    val gap = groupGridGap?.let { "; gap: $it" }.orEmpty()
    appendLine("layout: grid { columns: $columns$gap }")
  }

private fun IndentedStringBuilder.appendHidden() {
  appendLine("$HIDDEN_CLASS {")
  indent { appendLine("style.opacity: 0") }
  appendLine("}")
}

private fun IndentedStringBuilder.appendGroupLabelSpecifier(config: D2ClassesConfig) =
  with(config) {
    position ?: return@with // e.g. top-right
    if (location == null) {
      appendLine("label.near: $position")
    } else {
      // need to swap the order to "left-center" if we have a location specifier prefix
      val rejiggedPosition =
        if (position in setOf<Position>(CenterLeft, CenterRight)) {
          position.toString().split("-").let { str -> "${str[1]}-${str[0]}" }
        } else {
          position.toString()
        }
      val position =
        when (location) {
          Location.Inside -> ""
          Location.Border -> "$location-"
          Location.Outside -> "$location-"
        }
      appendLine("label.near: $position$rejiggedPosition")
    }
  }

private fun IndentedStringBuilder.appendStyles(config: D2ClassesConfig) =
  with(config) {
    direction?.let { appendLine("direction: $it") }
    appendLayout(config)

    if (rootStyle.isEmpty()) return@with
    appendLine("style: {")
    indent {
      rootStyle.forEach { (key, value) ->
        appendLine("$key: \"$value\"")
      }
    }
    appendLine("}")
  }

private fun IndentedStringBuilder.appendLayout(config: D2ClassesConfig) =
  with(config) {
    if (layoutEngine != LayoutEngine.Tala || hierarchical != true) return@with
    if (orthogonal == null) {
      appendLine("layout: hierarchical")
    } else {
      appendLine("layout: hierarchical { orthogonal: $orthogonal }")
    }
  }

private fun IndentedStringBuilder.appendVars(config: D2ClassesConfig) =
  with(config) {
    val attrs =
      mapOf<String, Any?>(
        "layout-engine" to layoutEngine?.value,
        "pad" to pad,
        "sketch" to sketch,
        "center" to center,
      )
    val overrides =
      mapOf("theme-overrides" to themeOverrides, "dark-theme-overrides" to darkThemeOverrides)
        .filterValues { it.isNotEmpty() }
    if (attrs.count { it.value != null } == 0 && overrides.isEmpty()) {
      return@with
    }

    appendLine("vars: {")
    indent {
      appendLine("d2-config: {")
      indent {
        attrs.sortedByKeys().forEach { (key, value) ->
          if (value != null) {
            appendLine("$key: $value")
          }
        }
        overrides.forEach { (key, colors) ->
          appendLine("$key: {")
          indent {
            // quoted, since an unquoted hex code would start a comment
            colors.sortedByKeys().forEach { (code, color) -> appendLine("$code: \"$color\"") }
          }
          appendLine("}")
        }
      }
      appendLine("}")
    }
    appendLine("}")
  }

private fun IndentedStringBuilder.appendGlobs(config: D2ClassesConfig) =
  config.globalProps?.let { props ->
    props.sortedByKeys().forEach { (key, value) ->
      appendLine("$key: $value")
    }
  }

private val ANIMATABLE_LINK_TYPES = setOf<LinkStyle>(Dashed, Dotted)
