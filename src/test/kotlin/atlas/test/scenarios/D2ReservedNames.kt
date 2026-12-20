package atlas.test.scenarios

import atlas.test.D2Scenario
import atlas.test.javaBuildScript

// `layout` and `grid-map` are reserved keywords from D2 0.12.0
internal object D2ReservedNames : D2Scenario {
  override val atlasConfig = "groupProjects = true"

  override val subprojectBuildFiles =
    mapOf(
      "feature:layout" to
        """
      $javaBuildScript
      dependencies {
        implementation(project(":feature:grid-map"))
      }
    """
          .trimIndent(),
      "feature:grid-map" to javaBuildScript,
    )
}
