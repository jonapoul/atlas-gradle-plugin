package atlas.test.scenarios

import atlas.test.D2Scenario
import atlas.test.FAKE_D2

/**
 * Runs a fake `d2` (see [atlas.test.writeFakeD2]), so the rendered "chart" is the list of arguments
 * D2 would get.
 */
internal object D2CliFlags : D2Scenario by D2Basic {
  override val atlasConfig =
    """
    projectTypes.useDefaults()

    d2 {
      executable = file("$FAKE_D2")
      fileFormat = FileFormat.Ascii
      asciiMode = AsciiMode.Standard
      noXmlTag = true
      omitVersion = true
      timeout = 300
      theme = Theme.Aubergine
      themeDark = Theme.DarkMauve

      // layout engine options arrive as a read-only map, which the flags above get added to
      layoutEngine.elk {
        nodeSelfLoop = 50
        edgeEdgeBetweenLayers = 10
        mergeEdges = true
        edgeRouting = ElkEdgeRouting.Polyline
        forceRepulsion = 2.5f
        mrTreeSearchOrder = ElkMrTreeSearchOrder.Bfs
      }

      fonts {
        regular = file("font.ttf")
        monoBold = file("font.ttf")
      }
    }
    """
      .trimIndent()
}
