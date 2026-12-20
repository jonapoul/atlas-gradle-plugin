package atlas.test

import atlas.core.Framework
import blueprint.test.FileTree
import blueprint.test.Scenario as BlueprintScenario
import blueprint.test.ScenarioTest as BlueprintScenarioTest
import java.io.File

@Suppress("AbstractClassCanBeConcreteClass")
internal abstract class ScenarioTest : BlueprintScenarioTest() {
  override val gradleVersion = GRADLE_VERSION

  private var current: FileTree = fileTree {}

  override val fileTree: FileTree
    get() = current

  protected operator fun Scenario.invoke(test: BlueprintScenario.() -> Unit) {
    current = toFileTree()
    super.runScenario(defaultRunner(), test)
  }

  protected fun Scenario.withIntermediatesInProjectDir(test: BlueprintScenario.() -> Unit) {
    val base = this
    val newScenario =
      object : Scenario by base {
        override val atlasConfig =
          (frameworks - Framework.Mermaid).joinToString(
            separator = "\n",
            prefix = base.atlasConfig + "\n",
          ) { framework ->
            "$framework { intermediateFilesInBuildDir = false }"
          }
      }
    newScenario(test)
  }

  private fun Scenario.toFileTree(): FileTree =
    FileTree.Builder(relativeRootPath = "")
      .apply {
        settingsFileName(settingsFile())
        rootBuildFile?.let { buildFileName(it) }
        "gradle.properties"(gradleProperties())

        subprojectBuildFiles.forEach { (path, contents) ->
          val directory = path.toDirectoryPath()
          directory { buildFileName(contents) }
        }
      }
      .build()

  private fun Scenario.settingsFile() = buildString {
    // The `atlas` extension accessor shadows the `atlas` package inside a settings script, so
    // scenarios can't fully qualify Atlas types there - everything they might name gets imported.
    // Framework packages are only pulled in when the scenario uses them, because D2 and Graphviz
    // share several type names (FileFormat, LayoutEngine, Shape, ArrowType).
    val imports =
      frameworks.flatMap { f ->
        listOf("atlas.$f.*", "atlas.$f.tasks.*")
      } + "atlas.core.*"
    imports.forEach { appendLine("import $it") }
    appendLine()

    appendLine(PLUGIN_MANAGEMENT_KTS)
    appendLine()

    if (isGroovy) {
      appendLine("plugins { id '$pluginId' }")
    } else {
      appendLine("plugins { id(\"$pluginId\") }")
    }
    appendLine()

    // This has to come after `plugins { }`, which only tolerates pluginManagement before it
    appendLine(DEPENDENCY_RESOLUTION_MANAGEMENT_KTS)
    repositoriesMode?.let { mode ->
      val qualified = "org.gradle.api.initialization.resolve.RepositoriesMode.$mode"
      if (isGroovy) {
        appendLine("dependencyResolutionManagement.repositoriesMode = $qualified")
      } else {
        appendLine("dependencyResolutionManagement.repositoriesMode.set($qualified)")
      }
    }
    appendLine()

    subprojectBuildFiles.keys.forEach { path ->
      if (isGroovy) appendLine("include(':$path')") else appendLine("include(\":$path\")")
    }
    appendLine()

    appendLine(atlasBlock())
  }

  private fun Scenario.atlasBlock(): String {
    val body =
      frameworks.map { framework -> "  $framework()" } +
        atlasConfig.trimIndent().lines().filter(String::isNotBlank).map { "  $it" }
    return if (body.isEmpty()) "" else body.joinToString("\n", "atlas {\n", "\n}\n")
  }

  private fun Scenario.gradleProperties() = buildString {
    appendLine("android.useAndroidX=true")
    // Atlas is built to work under isolated projects, so every scenario runs with it enabled by
    // default
    appendLine("org.gradle.unsafe.isolated-projects=true")
    appendLine(gradlePropertiesFile)
  }

  private fun String.toDirectoryPath() =
    split(":").filter(String::isNotEmpty).joinToString(File.separator)

  private val Scenario.buildFileName
    get() = if (isGroovy) "build.gradle" else "build.gradle.kts"

  private val Scenario.settingsFileName
    get() = if (isGroovy) "settings.gradle" else "settings.gradle.kts"
}

// Blueprint's DEFAULT_REPOSITORIES_KTS bundles these two together, but the settings plugin has to
// be applied between them, so we declare them separately here.
private val PLUGIN_MANAGEMENT_KTS =
  """
  pluginManagement {
    repositories {
      google()
      maven {
        name = "MavenCentralMirror"
        setUrl("https://maven-central.storage-download.googleapis.com/maven2/")
      }
      mavenCentral()
      gradlePluginPortal()
    }
  }
  """
    .trimIndent()

private val DEPENDENCY_RESOLUTION_MANAGEMENT_KTS =
  """
  dependencyResolutionManagement {
    repositories {
      google()
      maven {
        name = "MavenCentralMirror"
        setUrl("https://maven-central.storage-download.googleapis.com/maven2/")
      }
      mavenCentral()
    }
  }
  """
    .trimIndent()
