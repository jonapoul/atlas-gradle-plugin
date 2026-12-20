package atlas.d2.internal

import assertk.assertThat
import atlas.core.ProjectType
import atlas.core.Replacement
import atlas.core.internal.ProjectLink
import atlas.d2.d2Writer
import atlas.test.Abc
import atlas.test.LowestLevelOfSubprojects
import atlas.test.OneLevelOfSubprojects
import atlas.test.OneLevelOfSubprojectsWithReplacements
import atlas.test.ProjectLayout
import atlas.test.ProjectWithNoLinks
import atlas.test.SingleNestedProjectWithNoLinks
import atlas.test.TwoLevelsOfSubprojects
import atlas.test.projectLink
import atlas.test.typedProject
import blueprint.test.isEqualToTrimmed
import kotlin.test.Test

internal class D2WriterTest {
  @Test
  fun `Base config with no project types`() {
    val writer =
      d2Writer(
        layout = OneLevelOfSubprojects,
        groupProjects = false,
      )

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'app': ':app'
        'data_a': ':data:a'
        'data_b': ':data:b'
        'domain_a': ':domain:a'
        'domain_b': ':domain:b'
        'ui_a': ':ui:a'
        'ui_b': ':ui:b'
        'ui_c': ':ui:c'
        'app' -> 'ui_a' { class: link-implementation }
        'app' -> 'ui_b' { class: link-implementation }
        'app' -> 'ui_c' { class: link-implementation }
        'domain_a' -> 'data_a' { class: link-implementation }
        'domain_b' -> 'data_a' { class: link-implementation }
        'domain_b' -> 'data_b' { class: link-implementation }
        'ui_a' -> 'domain_a' { class: link-implementation }
        'ui_b' -> 'domain_b' { class: link-implementation }
        'ui_c' -> 'domain_a' { class: link-implementation }
        'ui_c' -> 'domain_b' { class: link-implementation }
        vars: {
          d2-legend: {
            project-dummy1.class: hidden
            project-dummy2.class: hidden
            project-dummy1 -> project-dummy2: 'implementation' { class: link-implementation }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Lowest level of a multi-level hierarchy`() {
    val writer =
      d2Writer(
        layout = LowestLevelOfSubprojects,
        thisPath = ":ui:c",
      )

    // then the single project is written to the chart on its lonesome
    assertThat(writer())
      .isEqualToTrimmed(
        """
        'ui_c': ':ui:c'
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Grouping projects`() {
    val writer =
      d2Writer(
        layout = OneLevelOfSubprojects,
        groupProjects = true,
      )

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'app': ':app'
        'data': ':data' {
          class: container
          'a': ':a'
          'b': ':b'
        }
        'domain': ':domain' {
          class: container
          'a': ':a'
          'b': ':b'
        }
        'ui': ':ui' {
          class: container
          'a': ':a'
          'b': ':b'
          'c': ':c'
        }
        'app' -> 'ui'.'a' { class: link-implementation }
        'app' -> 'ui'.'b' { class: link-implementation }
        'app' -> 'ui'.'c' { class: link-implementation }
        'domain'.'a' -> 'data'.'a' { class: link-implementation }
        'domain'.'b' -> 'data'.'a' { class: link-implementation }
        'domain'.'b' -> 'data'.'b' { class: link-implementation }
        'ui'.'a' -> 'domain'.'a' { class: link-implementation }
        'ui'.'b' -> 'domain'.'b' { class: link-implementation }
        'ui'.'c' -> 'domain'.'a' { class: link-implementation }
        'ui'.'c' -> 'domain'.'b' { class: link-implementation }
        vars: {
          d2-legend: {
            project-dummy1.class: hidden
            project-dummy2.class: hidden
            project-dummy1 -> project-dummy2: 'implementation' { class: link-implementation }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Grouping projects with replacements`() {
    val writer =
      d2Writer(
        layout = OneLevelOfSubprojectsWithReplacements,
        groupProjects = true,
        replacements = setOf(Replacement(pattern = "^:projects:".toRegex(), replacement = ":")),
      )

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'app': ':app'
        'data': ':data' {
          class: container
          'a': ':a'
          'b': ':b'
        }
        'domain': ':domain' {
          class: container
          'a': ':a'
          'b': ':b'
        }
        'ui': ':ui' {
          class: container
          'a': ':a'
          'b': ':b'
          'c': ':c'
        }
        'app' -> 'ui'.'a' { class: link-implementation }
        'app' -> 'ui'.'b' { class: link-implementation }
        'app' -> 'ui'.'c' { class: link-implementation }
        'domain'.'a' -> 'data'.'a' { class: link-implementation }
        'domain'.'b' -> 'data'.'a' { class: link-implementation }
        'domain'.'b' -> 'data'.'b' { class: link-implementation }
        'ui'.'a' -> 'domain'.'a' { class: link-implementation }
        'ui'.'b' -> 'domain'.'b' { class: link-implementation }
        'ui'.'c' -> 'domain'.'a' { class: link-implementation }
        'ui'.'c' -> 'domain'.'b' { class: link-implementation }
        vars: {
          d2-legend: {
            project-dummy1.class: hidden
            project-dummy2.class: hidden
            project-dummy1 -> project-dummy2: 'implementation' { class: link-implementation }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Grouping projects with sub-subgraphs`() {
    val writer =
      d2Writer(
        layout = TwoLevelsOfSubprojects,
        groupProjects = true,
      )

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'app': ':app'
        'data': ':data' {
          class: container
          'a': ':a'
          'b': ':b'
          'sub': ':sub' {
            class: container
            'sub1': ':sub1'
            'sub2': ':sub2'
          }
        }
        'domain': ':domain' {
          class: container
          'a': ':a'
          'b': ':b'
        }
        'ui': ':ui' {
          class: container
          'a': ':a'
          'b': ':b'
          'c': ':c'
        }
        'app' -> 'ui'.'a' { class: link-implementation }
        'app' -> 'ui'.'b' { class: link-implementation }
        'app' -> 'ui'.'c' { class: link-implementation }
        'domain'.'a' -> 'data'.'a' { class: link-implementation }
        'domain'.'a' -> 'data'.'sub'.'sub1' { class: link-implementation }
        'domain'.'a' -> 'data'.'sub'.'sub2' { class: link-implementation }
        'domain'.'b' -> 'data'.'a' { class: link-implementation }
        'domain'.'b' -> 'data'.'b' { class: link-implementation }
        'ui'.'a' -> 'domain'.'a' { class: link-implementation }
        'ui'.'b' -> 'domain'.'b' { class: link-implementation }
        'ui'.'c' -> 'domain'.'a' { class: link-implementation }
        'ui'.'c' -> 'domain'.'b' { class: link-implementation }
        vars: {
          d2-legend: {
            project-dummy1.class: hidden
            project-dummy2.class: hidden
            project-dummy1 -> project-dummy2: 'implementation' { class: link-implementation }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Single project with no links`() {
    val writer = d2Writer(layout = ProjectWithNoLinks)

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'app': ':app' { class: project-red }
        vars: {
          d2-legend: {
            project-red: 'red' { class: project-red }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Single nested project with no links`() {
    val writer =
      d2Writer(
        layout = SingleNestedProjectWithNoLinks,
        groupProjects = true,
        thisPath = ":a:b",
      )

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'a': ':a' {
          class: container
          'b': ':b' { class: project-red }
        }
        vars: {
          d2-legend: {
            project-red: 'red' { class: project-red }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Graph with link types`() {
    val writer =
      d2Writer(
        layout = D2AbcWithLinkStyles,
        thisPath = ":a",
      )

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'a': ':a'
        'b': ':b'
        'c': ':c'
        'a' -> 'b' { class: link-api }
        'a' -> 'c' { class: link-implementation }
        vars: {
          d2-legend: {
            project-dummy1.class: hidden
            project-dummy2.class: hidden
            project-dummy1 -> project-dummy2: 'api' { class: link-api }
            project-dummy1 -> project-dummy2: 'implementation' { class: link-implementation }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Projects named after D2 keywords are quoted`() {
    val writer =
      d2Writer(
        layout = KeywordNamedProjects,
        groupProjects = true,
        thisPath = ":feature:style",
      )

    assertThat(writer())
      .isEqualToTrimmed(
        """
        'feature': ':feature' {
          class: container
          'Label': ':Label'
          'style': ':style'
          'layout': ':layout'
          'grid-map': ':grid-map'
        }
        'feature'.'style' -> 'feature'.'Label' { class: link-implementation }
        'feature'.'style' -> 'feature'.'grid-map' { class: link-implementation }
        'feature'.'style' -> 'feature'.'layout' { class: link-implementation }
        vars: {
          d2-legend: {
            project-dummy1.class: hidden
            project-dummy2.class: hidden
            project-dummy1 -> project-dummy2: 'implementation' { class: link-implementation }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Labels are written literally`() {
    val type = ProjectType(name = $$"It's #1 ${cost}", color = "red", properties = emptyMap())
    val writer =
      d2Writer(
        layout =
          object : ProjectLayout {
            override val projects = setOf(typedProject(":app", type))
            override val links = emptySet<ProjectLink>()
          },
        thisPath = ":app",
      )

    assertThat(writer())
      .isEqualToTrimmed(
        $$"""
        'app': ':app' { class: project-Its1cost }
        vars: {
          d2-legend: {
            project-Its1cost: 'It''s #1 ${cost}' { class: project-Its1cost }
          }
        }
        ...@../classes.d2
        """
          .trimIndent(),
      )
  }

  private object KeywordNamedProjects : ProjectLayout {
    // `layout` and `grid-map` are reserved from D2 0.12.0
    override val projects =
      setOf(
        typedProject(":feature:Label"),
        typedProject(":feature:style"),
        typedProject(":feature:layout"),
        typedProject(":feature:grid-map"),
      )
    override val links =
      setOf(
        projectLink(fromPath = ":feature:style", toPath = ":feature:Label"),
        projectLink(fromPath = ":feature:style", toPath = ":feature:layout"),
        projectLink(fromPath = ":feature:style", toPath = ":feature:grid-map"),
      )
  }

  private object D2AbcWithLinkStyles : ProjectLayout by Abc {
    override val links =
      setOf(
        projectLink(
          fromPath = ":a",
          toPath = ":b",
          configuration = "api",
          style = Dashed,
          color = "orange",
        ),
        projectLink(fromPath = ":a", toPath = ":c", style = Bold),
      )
  }
}
