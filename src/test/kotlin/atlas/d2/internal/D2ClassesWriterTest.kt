package atlas.d2.internal

import assertk.assertThat
import atlas.core.Framework
import atlas.core.LinkType
import atlas.core.ProjectType
import blueprint.test.isEqualToTrimmed
import kotlin.test.Test

internal class D2ClassesWriterTest {
  @Test
  fun `Tooltips are written literally`() {
    val tooltip = mapOf(Framework.D2.value to mapOf("tooltip" to $$"It's \"$1\""))
    val config =
      D2ClassesConfig(
        projectTypes = listOf(ProjectType(name = "Lib", color = "red", properties = tooltip)),
        linkTypes = listOf(LinkType(configuration = "api", properties = tooltip)),
      )

    assertThat(writeD2Classes(config))
      .isEqualToTrimmed(
        $$"""
        classes: {
          project-Lib {
            style.fill: "red"
            tooltip: 'It''s "$1"'
          }
          link-api {
            tooltip: 'It''s "$1"'
          }
          container {
          }
          hidden {
            style.opacity: 0
          }
        }
        """
          .trimIndent(),
      )
  }
}
