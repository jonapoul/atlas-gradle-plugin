package atlas.d2.tasks

import atlas.core.internal.ATLAS_TASK_GROUP
import atlas.core.internal.AtlasConfig
import atlas.core.internal.Variant
import atlas.core.internal.logIfConfigured
import atlas.core.internal.outputFile
import atlas.core.internal.singleFile
import atlas.core.tasks.AtlasGenerationTask
import atlas.core.tasks.TaskWithOutputFile
import atlas.d2.AsciiMode
import atlas.d2.FileFormat
import atlas.d2.Theme
import atlas.d2.internal.D2SpecImpl
import atlas.d2.internal.d2OnPath
import atlas.d2.internal.downloadedD2
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity.NONE
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.process.ExecOperations

/**
 * Executes `d2` with the configured inputs to generate an image file. [executable] is whichever of
 * the configured one, the one on the system PATH or a downloaded one applies.
 *
 * Just so I don't forget, [classesFile] is only used to force regeneration if the classes file
 * updates, since we don't directly read it in this task.
 */
@CacheableTask
public abstract class ExecD2 : DefaultTask(), AtlasGenerationTask, TaskWithOutputFile {
  @get:[PathSensitive(NONE) InputFile]
  public abstract val classesFile: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile]
  public abstract val inputFile: RegularFileProperty
  @get:Input public abstract val outputFormat: Property<FileFormat>
  @get:[Input Optional]
  public abstract val animateInterval: Property<Int>
  @get:[Input Optional]
  public abstract val asciiMode: Property<AsciiMode>
  @get:[Input Optional]
  public abstract val noXmlTag: Property<Boolean>
  @get:[Input Optional]
  public abstract val omitVersion: Property<Boolean>
  @get:[Input Optional]
  public abstract val scale: Property<Float>
  @get:[Input Optional]
  public abstract val timeoutSeconds: Property<Int>
  @get:[Input Optional]
  public abstract val theme: Property<Theme>
  @get:[Input Optional]
  public abstract val darkTheme: Property<Theme>
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontRegular: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontItalic: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontBold: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontSemibold: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontMono: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontMonoBold: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontMonoItalic: RegularFileProperty
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val fontMonoSemibold: RegularFileProperty
  @get:[Input Optional]
  public abstract val cliArguments: MapProperty<String, String>
  @get:[PathSensitive(NONE) InputFile Optional]
  public abstract val executable: RegularFileProperty
  @get:OutputFile abstract override val outputFile: RegularFileProperty
  @get:Inject public abstract val execOperations: ExecOperations

  init {
    group = ATLAS_TASK_GROUP
  }

  // Not using kotlin setter because this pulls a property value
  override fun getDescription(): String =
    "Uses D2 to convert a text diagram into a ${outputFormat.get()} file"

  @TaskAction
  public fun execute() {
    val outputFile = outputFile.get().asFile
    val fonts =
      mapOf(
          "font-regular" to fontRegular,
          "font-italic" to fontItalic,
          "font-bold" to fontBold,
          "font-semibold" to fontSemibold,
          "font-mono" to fontMono,
          "font-mono-bold" to fontMonoBold,
          "font-mono-italic" to fontMonoItalic,
          "font-mono-semibold" to fontMonoSemibold,
        )
        .mapNotNull { (key, font) -> font.orNull?.let { key to it.asFile } }
        .toMap()

    val flags =
      cliFlags(
        format = outputFormat.get(),
        cliArguments = cliArguments.getOrElse(emptyMap()),
        animateInterval = animateInterval.orNull,
        asciiMode = asciiMode.orNull,
        noXmlTag = noXmlTag.getOrElse(false),
        omitVersion = omitVersion.getOrElse(false),
        scale = scale.orNull,
        timeoutSeconds = timeoutSeconds.orNull,
        theme = theme.orNull,
        darkTheme = darkTheme.orNull,
        fonts = fonts,
      )

    val output = ByteArrayOutputStream()
    val command =
      listOf(
        executable.orNull?.asFile?.absolutePath ?: "d2",
        inputFile.get().asFile.absolutePath,
        outputFile.absolutePath,
      ) + flags

    logger.info("Starting d2: '$command'")
    // d2 writes the chart itself, so anything it prints is only worth showing if it fails
    val result = execOperations.exec { spec ->
      spec.standardOutput = output
      spec.errorOutput = output
      // D2 0.10.1 adds a progress bar to animated GIFs. It's meant for multi-board tours, which
      // Atlas never makes. An env var rather than a flag, since older versions reject the flag.
      spec.environment("D2_ANIMATE_PROGRESS", "false")
      spec.isIgnoreExitValue = true
      spec.commandLine(command)
    }

    if (result.exitValue != 0) {
      val cmd = command.joinToString(separator = " ")
      throw GradleException("Error code ${result.exitValue} running '$cmd':\n $output")
    }

    logIfConfigured(outputFile)
  }

  internal companion object {
    /** The `--key=value` flags passed to d2 after its input and output paths. */
    @Suppress("LongParameterList")
    internal fun cliFlags(
      format: FileFormat,
      cliArguments: Map<String, String> = emptyMap(),
      animateInterval: Int? = null,
      asciiMode: AsciiMode? = null,
      noXmlTag: Boolean = false,
      omitVersion: Boolean = false,
      scale: Float? = null,
      timeoutSeconds: Int? = null,
      theme: Theme? = null,
      darkTheme: Theme? = null,
      fonts: Map<String, File> = emptyMap(),
    ): List<String> {
      val args = cliArguments.toMutableMap()

      // D2 defaults this to 1000ms for gifs, so it's only passed along when explicitly configured.
      if (format == Gif) animateInterval?.let { args += "animate-interval" to it.toString() }
      if (format == Ascii) asciiMode?.let { args += "ascii-mode" to it.value }
      if (format == Svg && noXmlTag) args += "no-xml-tag" to "true"
      if (omitVersion) args += "omit-version" to "true"
      scale?.let { args += "scale" to it.toString() }
      timeoutSeconds?.let { args += "timeout" to it.toString() }
      // Flags rather than d2-config keys, since D2 0.10.1 renamed the keys and older versions
      // reject the new names
      theme?.let { args += "theme" to it.value.toString() }
      darkTheme?.let { args += "dark-theme" to it.value.toString() }
      fonts.forEach { (key, font) -> args += key to font.absolutePath }

      return args.map { (key, value) -> "--$key=$value" }
    }

    internal fun get(target: Project, name: String): TaskProvider<ExecD2> =
      target.tasks.named(name, ExecD2::class.java)

    internal fun <T : TaskWithOutputFile> register(
      target: Project,
      config: AtlasConfig,
      spec: D2SpecImpl,
      variant: Variant,
      d2FileTask: TaskProvider<T>,
      classesFile: FileCollection,
    ): TaskProvider<ExecD2> =
      with(target) {
        val name = "execD2$variant"
        val execD2 = tasks.register(name, ExecD2::class.java)
        // Outside configure {}, since the download wiring may need an afterEvaluate hook
        val executable = d2Executable(spec, config)

        execD2.configure { task ->
          val d2File = d2FileTask.flatMap { it.outputFile }
          val imageFile = provider {
            outputFile(config, D2, variant, fileExtension = spec.fileFormat.get().value)
          }

          task.classesFile.fileProvider(classesFile.singleFile(D2Classes))
          task.dependsOn(classesFile)
          task.inputFile.convention(d2File)
          task.executable.convention(executable)
          task.outputFormat.convention(spec.fileFormat)
          task.outputFile.convention(layout.file(imageFile))
          task.cliArguments.convention(spec.layoutEngine.properties)
          task.animateInterval.convention(spec.animateInterval)
          task.asciiMode.convention(spec.asciiMode)
          task.noXmlTag.convention(spec.noXmlTag)
          task.omitVersion.convention(spec.omitVersion)
          task.scale.convention(spec.scale)
          task.timeoutSeconds.convention(spec.timeout)
          task.theme.convention(spec.theme)
          task.darkTheme.convention(spec.themeDark)
          with(spec.fonts) {
            task.fontRegular.convention(regular)
            task.fontItalic.convention(italic)
            task.fontBold.convention(bold)
            task.fontSemibold.convention(semibold)
            task.fontMono.convention(mono)
            task.fontMonoBold.convention(monoBold)
            task.fontMonoItalic.convention(monoItalic)
            task.fontMonoSemibold.convention(monoSemibold)
          }
        }

        return execD2
      }

    /**
     * The explicitly configured `d2` always wins. Otherwise it's the one on the PATH, or a download
     * if settings decided one is needed. See [atlas.d2.internal.d2DownloadVersion].
     */
    private fun Project.d2Executable(spec: D2SpecImpl, config: AtlasConfig): Provider<RegularFile> {
      val explicit = spec.executable.orElse(layout.file(spec.properties.executable.map(::File)))
      val version = config.d2DownloadVersion
      val fallback =
        if (version == null) layout.file(providers.d2OnPath()) else downloadedD2(version, config)
      return explicit.orElse(fallback)
    }
  }
}
