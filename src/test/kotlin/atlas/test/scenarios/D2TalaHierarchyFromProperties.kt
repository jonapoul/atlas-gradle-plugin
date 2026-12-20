package atlas.test.scenarios

import atlas.test.D2Scenario
import atlas.test.FAKE_D2

/** TALA's hierarchy settings from Gradle properties. They go in the classes file, not the CLI. */
internal object D2TalaHierarchyFromProperties : D2Scenario by D2Basic {
  override val atlasConfig =
    """
    d2 {
      executable = file("$FAKE_D2")
      fileFormat = FileFormat.Ascii
    }
    """
      .trimIndent()

  override val gradlePropertiesFile =
    """
    atlas.d2.layoutEngine=tala
    atlas.d2.layoutEngine.tala.seeds=1,2
    atlas.d2.layoutEngine.tala.hierarchical=true
    atlas.d2.layoutEngine.tala.orthogonal=false
    """
      .trimIndent()
}
