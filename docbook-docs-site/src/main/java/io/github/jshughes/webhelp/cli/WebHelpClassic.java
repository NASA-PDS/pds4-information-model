package io.github.jshughes.webhelp.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.HelpCommand;

/** Command-line entry point: {@code webhelp-classic <command> [options]}. */
@Command(
    name = "webhelp-classic",
    mixinStandardHelpOptions = true,
    versionProvider = VersionCommand.Provider.class,
    description = "Generate a WebHelp Classic style website from DocBook 5 XML.",
    subcommands = {
      ValidateCommand.class,
      GenerateCommand.class,
      PreviewCommand.class,
      CleanCommand.class,
      VersionCommand.class,
      BaselineCommand.class,
      HelpCommand.class
    })
public final class WebHelpClassic implements Runnable {

  @CommandLine.Spec CommandLine.Model.CommandSpec spec;

  /** Exit code: success. */
  public static final int OK = 0;

  /** Exit code: validation or generation reported errors. */
  public static final int FAILED = 1;

  /** Exit code: invalid usage or configuration. */
  public static final int USAGE = 2;

  @Override
  public void run() {
    spec.commandLine().usage(System.out);
  }

  /** Builds the configured picocli command line (also used by tests). */
  public static CommandLine commandLine() {
    CommandLine cl = new CommandLine(new WebHelpClassic());
    cl.setExecutionExceptionHandler(
        (ex, cmd, parseResult) -> {
          cmd.getErr().println("error: " + ex.getMessage());
          if (Boolean.getBoolean("webhelp.debug")) {
            ex.printStackTrace(cmd.getErr());
          }
          return ex instanceof io.github.jshughes.webhelp.core.WebHelpException ? USAGE : FAILED;
        });
    return cl;
  }

  public static void main(String[] args) {
    System.exit(commandLine().execute(args));
  }
}
