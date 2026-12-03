package atlas.core.internal

import atlas.core.LinkType
import java.io.File
import java.io.Serializable as JSerializable
import kotlin.text.RegexOption.IGNORE_CASE
import kotlinx.serialization.Serializable as KSerializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import org.gradle.api.Project
import org.gradle.api.artifacts.ConfigurationContainer
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.provider.Provider

internal fun readProjectLinks(inputFile: File): Set<ProjectLink> =
  inputFile.inputStream().use { stream ->
    AtlasJson.decodeFromStream(
      deserializer = SetSerializer(ProjectLink.serializer()),
      stream = stream,
    )
  }

internal fun writeProjectLinks(links: Collection<ProjectLink>, outputFile: File) {
  outputFile.outputStream().use { stream ->
    AtlasJson.encodeToStream(
      serializer = ListSerializer(ProjectLink.serializer()),
      stream = stream,
      value = links.sorted(),
    )
  }
}

internal fun writeProjectLinks(
  outputFile: File,
  fromPath: String,
  projectLinks: Map<String, List<String>>,
  linkTypes: Set<LinkType>,
): List<ProjectLink> {
  val links = projectLinks.toSortedMap()
  val matchers = linkTypes.map { t -> t to lazy { t.configuration.toRegex(IGNORE_CASE) } }
  val filteredLinks = mutableListOf<ProjectLink>()
  links.forEach { (toPath, configurations) ->
    configurations.sorted().forEach { config ->
      val type =
        matchers
          .firstOrNull { (t, regex) ->
            // treat the given string first as an exact match, then fall back to treating as regex
            t.configuration == config || regex.value.matches(config)
          }
          ?.first
      filteredLinks += ProjectLink(fromPath, toPath, config, type)
    }
  }
  writeProjectLinks(filteredLinks, outputFile)
  return filteredLinks
}

// Building the graph means reading every configuration and every dependency, so there's nothing to
// defer. The whole thing is already wrapped in a provider, and the lazy equivalents (matching,
// withType) would only move the realization to the forEach that consumes them.
@Suppress("LazyCollectionOperators")
internal fun createProjectLinks(
  project: Project,
  ignoredConfigs: Iterable<String>,
): Provider<Map<String, List<String>>> = project.provider {
  val map = hashMapOf<String, List<String>>()
  project.configurations.filterUseful(ignoredConfigs).forEach { c ->
    c.dependencies.filterIsInstance<ProjectDependency>().forEach { p ->
      map[p.path] = map.getOrElse(p.path) { emptyList() } + c.name
    }
  }
  map
}

@KSerializable
internal data class ProjectLink(
  val fromPath: String,
  val toPath: String,
  val configuration: String,
  val type: LinkType?,
) : JSerializable, Comparable<ProjectLink> {
  override fun compareTo(other: ProjectLink): Int =
    fromPath.compareTo(other.fromPath).takeIf { it != 0 }
      ?: toPath.compareTo(other.toPath).takeIf { it != 0 }
      ?: configuration.compareTo(other.configuration)
}

/** Every project path at either end of these links. */
internal fun Iterable<ProjectLink>.linkedPaths(): Set<String> = buildSet {
  this@linkedPaths.forEach { link ->
    add(link.fromPath)
    add(link.toPath)
  }
}

@Suppress("LazyCollectionOperators") // see createProjectLinks
private fun ConfigurationContainer.filterUseful(ignoredConfigs: Iterable<String>) = filter { c ->
  // Atlas's own aggregation configurations declare project dependencies purely to move files
  // around, so they'd otherwise draw a link from every project to the root
  !c.name.startsWith(ATLAS_CONFIGURATION_PREFIX) &&
    ignoredConfigs.none { blocked ->
      c.name.contains(blocked, ignoreCase = true)
    }
}
