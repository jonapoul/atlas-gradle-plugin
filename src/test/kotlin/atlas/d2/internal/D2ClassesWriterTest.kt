package atlas.d2.internal

import assertk.assertThat
import atlas.core.Framework
import atlas.core.LinkStyle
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

  @Test
  fun `Bold links are drawn thicker than D2's default stroke`() {
    val config =
      D2ClassesConfig(linkTypes = listOf(LinkType(configuration = "api", style = LinkStyle.Bold)))

    assertThat(writeD2Classes(config))
      .isEqualToTrimmed(
        """
        classes: {
          link-api {
            style.stroke-width: "2.5"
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
