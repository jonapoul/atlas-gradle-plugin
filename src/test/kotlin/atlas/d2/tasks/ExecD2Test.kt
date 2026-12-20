package atlas.d2.tasks

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.doesNotContain
import atlas.d2.RequiresD2
import atlas.test.ScenarioTest
import atlas.test.contains
import atlas.test.dryRunTasks
import atlas.test.resolve
import atlas.test.scenarios.D2Basic
import atlas.test.scenarios.D2CliFlags
import atlas.test.scenarios.D2CustomLayoutEngine
import atlas.test.scenarios.D2FailOnProjectRepos
import atlas.test.scenarios.D2PinnedVersion
import atlas.test.scenarios.D2ReservedNames
import atlas.test.scenarios.D2WithProjectRepositories
import atlas.test.scenarios.GroovyD2PreferSettings
import atlas.test.writeFakeD2
import blueprint.test.Scenario as BlueprintScenario
import blueprint.test.allTasksSuccessful
import blueprint.test.assertThatTask
import blueprint.test.buildsSuccessfully
import blueprint.test.childExists
import blueprint.test.outputContains
import blueprint.test.outputDoesNotContain
import blueprint.test.taskHadResult
import blueprint.test.withArgument
import blueprint.test.withGradleProperty
import java.io.File
import kotlin.test.Test

internal class ExecD2Test : ScenarioTest() {
  @Test
  fun `No extras are generated if no file formats have been declared`() = D2Basic {
    // when, then no PNGs, SVGs, or anything else were generated besides the dotfile
    assertThatTask("atlasGenerate")
      .withArgument("--dry-run")
      .buildsSuccessfully()
      .dryRunTasks()
      .containsExactlyInAnyOrder(
        ":writeD2Classes",
        ":a:writeProjectLinks",
        ":b:writeProjectLinks",
        ":c:writeProjectLinks",
        ":collateProjectLinks",
        ":a:writeProjectType",
        ":b:writeProjectType",
        ":c:writeProjectType",
        ":collateProjectTypes",
        ":a:writeProjectTree",
        ":a:writeD2Chart",
        ":a:execD2Chart",
        ":b:writeProjectTree",
        ":b:writeD2Chart",
        ":b:execD2Chart",
        ":c:writeProjectTree",
        ":c:writeD2Chart",
        ":c:execD2Chart",
        ":atlasWriteIndex",
        ":atlasGenerate",
        ":a:writeReadme",
        ":a:atlasGenerate",
        ":b:writeReadme",
        ":b:atlasGenerate",
        ":c:writeReadme",
        ":c:atlasGenerate",
      )
  }

  @Test
  @RequiresD2
  fun `Choose custom layout engine`() = D2CustomLayoutEngine {
    // when we specify the "neato" layout engine
    assertThatTask("execD2Chart").buildsSuccessfully().allTasksSuccessful()

    // then
    assertThat(rootDir)
      .childExists("a/chart-d2.svg")
      .childExists("b/chart-d2.svg")
      .childExists("c/chart-d2.svg")
  }

  @Test
  @RequiresD2
  fun `Rerun when changing properties in the classes file`() = D2CustomLayoutEngine {
    // First run - all tasks run
    assertThatTask(":a:execD2Chart")
      .buildsSuccessfully()
      .taskHadResult(":writeD2Classes", SUCCESS)
      .taskHadResult(":a:writeD2Chart", SUCCESS)
      .taskHadResult(":a:execD2Chart", SUCCESS)

    // Second run with no changes - skipped
    assertThatTask(":a:execD2Chart")
      .buildsSuccessfully()
      .taskHadResult(":writeD2Classes", UP_TO_DATE)
      .taskHadResult(":a:writeD2Chart", UP_TO_DATE)
      .taskHadResult(":a:execD2Chart", UP_TO_DATE)

    // Third run setting a property to change the classes file - classes are written, chart is not
    // but the output file is regenerated
    assertThatTask(":a:execD2Chart")
      .withGradleProperty("atlas.d2.pad", 50)
      .buildsSuccessfully()
      .taskHadResult(":writeD2Classes", SUCCESS)
      .taskHadResult(":a:writeD2Chart", UP_TO_DATE)
      .taskHadResult(":a:execD2Chart", SUCCESS)
  }

  @Test
  fun `Pass extra CLI flags to D2`() = D2CliFlags {
    rootDir.writeFakeD2()
    rootDir.resolve("font.ttf").writeText("")

    // when
    assertThatTask(":a:execD2Chart").buildsSuccessfully().taskHadResult(":a:execD2Chart", SUCCESS)

    // then the flags reached the command, which the fake d2 writes out
    val args = resolve("a/chart-d2.txt").readText()
    val font = rootDir.resolve("font.ttf").absolutePath
    assertThat(args)
      .contains("--ascii-mode=standard")
      .contains("--omit-version=true")
      .contains("--timeout=300")
      .contains("--theme=7")
      .contains("--dark-theme=200")
      .contains("--font-regular=$font")
      .contains("--font-mono-bold=$font")
      .contains("--elk-nodeSelfLoop=50")
      .contains("--elk-edgeEdgeBetweenLayers=10")
      .contains("--elk-mergeEdges=true")
      .contains("--elk-edgeRouting=polyline")
      .contains("--elk-forceRepulsion=2.5")
      .contains("--elk-mrtreeSearchOrder=bfs")
      // only used for SVGs
      .doesNotContain("--no-xml-tag")
  }

  @Test fun `Download d2 instead of using the PATH`() = D2Basic { assertD2Downloaded() }

  @Test
  fun `Download d2 when its version is set`() = D2PinnedVersion {
    assertD2Downloaded(source = "auto")
  }

  @Test
  fun `Download d2 when settings repositories are preferred`() = GroovyD2PreferSettings {
    assertD2Downloaded()
  }

  @Test
  @RequiresD2
  fun `Render projects named after reserved D2 keywords`() = D2ReservedNames {
    assertThatTask("execD2Chart").buildsSuccessfully().allTasksSuccessful()

    assertThat(rootDir)
      .childExists("feature/layout/chart-d2.svg")
      .childExists("feature/grid-map/chart-d2.svg")
  }

  @Test
  @RequiresD2
  fun `Use d2 from the PATH by default`() = D2Basic {
    assertThatTask(":a:execD2Chart")
      .withArgument("--info")
      .buildsSuccessfully()
      .outputContains("Starting d2: '[${d2OnPath()}")
      .outputDoesNotContain("/transformed/d2")
  }

  private fun d2OnPath(): String =
    System.getenv("PATH")
      .split(File.pathSeparator)
      .map { File(it, "d2") }
      .first { it.isFile && it.canExecute() }
      .absolutePath

  @Test
  fun `Download d2 when projects declare their own repositories`() = D2WithProjectRepositories {
    assertD2Downloaded()
  }

  @Test
  fun `Download d2 when project repositories are forbidden`() = D2FailOnProjectRepos {
    assertD2Downloaded()
  }

  private fun BlueprintScenario.assertD2Downloaded(source: String = "download") {
    // when
    assertThatTask(":a:execD2Chart")
      .withGradleProperty("atlas.d2.executableSource", source)
      .withArgument("--info")
      .buildsSuccessfully()
      .taskHadResult(":a:execD2Chart", SUCCESS)
      // then the binary unpacked from the download ran, not whatever's on the PATH
      .outputContains("/transformed/d2")

    assertThat(rootDir).childExists("a/chart-d2.svg")

    // and a second run is up to date
    assertThatTask(":a:execD2Chart")
      .withGradleProperty("atlas.d2.executableSource", source)
      .buildsSuccessfully()
      .taskHadResult(":a:execD2Chart", UP_TO_DATE)
  }
}
