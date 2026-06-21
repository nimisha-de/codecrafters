 
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Scanner;

public class Main {

    private static String[] parseCommand(String input) {
        ArrayList<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\\' && !inSingleQuotes && !inDoubleQuotes) {
                if (i + 1 < input.length()) {
                    current.append(input.charAt(i + 1));
                    i++;
                }
            }
            else if (c == '\\' && inDoubleQuotes) {
                if (i + 1 < input.length()) {
                    char next = input.charAt(i + 1);

                    if (next == '"' || next == '\\') {
                        current.append(next);
                        i++;
                    } else {
                        current.append('\\');
                    }
                } else {
                    current.append('\\');
                }
            }
            else if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
            }
            else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
            }
            else if (Character.isWhitespace(c)
                    && !inSingleQuotes
                    && !inDoubleQuotes) {

                if (current.length() > 0) {
                    args.add(current.toString());
                    current.setLength(0);
                }
            }
            else {
                current.append(c);
            }
        }

        if (current.length() > 0) {
            args.add(current.toString());
        }

        return args.toArray(new String[0]);
    }

    private static class Redirection {
        String[] command;
        String outputFile;
        boolean outputAppend;
        String errorFile;
        boolean errorAppend;
    }

    private static Redirection parseRedirection(String[] parts) {
        ArrayList<String> command = new ArrayList<>();
        String outputFile = null;
        boolean outputAppend = false;
        String errorFile = null;
        boolean errorAppend = false;

        int i = 0;
        while (i < parts.length) {
            String token = parts[i];

            if ((token.equals(">") || token.equals("1>")) && i + 1 < parts.length) {
                outputFile = parts[i + 1];
                outputAppend = false;
                i += 2;
            }
            else if ((token.equals(">>") || token.equals("1>>")) && i + 1 < parts.length) {
                outputFile = parts[i + 1];
                outputAppend = true;
                i += 2;
            }
            else if (token.equals("2>") && i + 1 < parts.length) {
                errorFile = parts[i + 1];
                errorAppend = false;
                i += 2;
            }
            else if (token.equals("2>>") && i + 1 < parts.length) {
                errorFile = parts[i + 1];
                errorAppend = true;
                i += 2;
            }
            else {
                command.add(token);
                i++;
            }
        }

        Redirection r = new Redirection();
        r.command = command.toArray(new String[0]);
        r.outputFile = outputFile;
        r.outputAppend = outputAppend;
        r.errorFile = errorFile;
        r.errorAppend = errorAppend;
        return r;
    }

    private static class BackgroundJob {
        int jobNumber;
        long pid;
        Process process;
        String commandLine;
        String status;

        BackgroundJob(int jobNumber, long pid, Process process, String commandLine) {
            this.jobNumber = jobNumber;
            this.pid = pid;
            this.process = process;
            this.commandLine = commandLine;
            this.status = "Running";
        }
    }

    private static void closeQuietly(FileOutputStream fos) {
        if (fos != null) {
            try {
                fos.close();
            }
            catch (IOException ignored) {
            }
        }
    }

    private static void updateJobStatuses(ArrayList<BackgroundJob> backgroundJobs) {
        for (BackgroundJob job : backgroundJobs) {
            if (job.status.equals("Running") && !job.process.isAlive()) {
                job.status = "Done";
            }
        }
    }

    private static void reapBeforePrompt(ArrayList<BackgroundJob> backgroundJobs, PrintStream outStream) {
        updateJobStatuses(backgroundJobs);

        int idx = 0;
        while (idx < backgroundJobs.size()) {
            BackgroundJob job = backgroundJobs.get(idx);

            if (job.status.equals("Done")) {
                String marker;
                if (idx == backgroundJobs.size() - 1) {
                    marker = "+";
                } else if (idx == backgroundJobs.size() - 2) {
                    marker = "-";
                } else {
                    marker = " ";
                }

                outStream.println(
                    "[" + job.jobNumber + "]" + marker + "  "
                    + String.format("%-24s", job.status)
                    + job.commandLine
                );
                backgroundJobs.remove(idx);
            } else {
                idx++;
            }
        }
    }

    private static int getSmallestAvailableJobNumber(ArrayList<BackgroundJob> backgroundJobs) {
        int candidate = 1;
        while (true) {
            boolean occupied = false;
            for (BackgroundJob job : backgroundJobs) {
                if (job.jobNumber == candidate) {
                    occupied = true;
                    break;
                }
            }
            if (!occupied) {
                return candidate;
            }
            candidate++;
        }
    }

    private static boolean checkIsBuiltin(String commandName) {
        return commandName.equals("pwd")
                || commandName.equals("cd")
                || commandName.equals("echo")
                || commandName.equals("type")
                || commandName.equals("jobs");
    }

    private static void executeBuiltin(String[] parts, String currentDirectory, ArrayList<BackgroundJob> backgroundJobs, PrintStream outStream, PrintStream errStream) {
        String commandName = parts[0];

        if (commandName.equals("pwd")) {
            outStream.println(currentDirectory);
        }
        else if (commandName.equals("cd")) {
            String path = parts.length > 1 ? parts[1] : "";
            try {
                File dir;
                if (path.equals("~")) {
                    dir = new File(System.getenv("HOME"));
                } else if (new File(path).isAbsolute()) {
                    dir = new File(path);
                } else {
                    dir = new File(currentDirectory, path);
                }

                if (dir.exists() && dir.isDirectory()) {
                    // Handled synchronously in the main thread loop
                } else {
                    errStream.println("cd: " + path + ": No such file or directory");
                }
            } catch (Exception e) {
                errStream.println("cd: " + path + ": No such file or directory");
            }
        }
        else if (commandName.equals("echo")) {
            StringBuilder output = new StringBuilder();
            for (int i = 1; i < parts.length; i++) {
                if (i > 1) {
                    output.append(" ");
                }
                output.append(parts[i]);
            }
            outStream.println(output);
        }
        else if (commandName.equals("jobs")) {
            updateJobStatuses(backgroundJobs);
            for (int idx = 0; idx < backgroundJobs.size(); idx++) {
                BackgroundJob job = backgroundJobs.get(idx);
                String marker = (idx == backgroundJobs.size() - 1) ? "+" : ((idx == backgroundJobs.size() - 2) ? "-" : " ");
                
                String displayCommand = job.commandLine;
                if (job.status.equals("Running")) {
                    displayCommand = displayCommand + " &";
                }
                
                outStream.println("[" + job.jobNumber + "]" + marker + "  " + String.format("%-24s", job.status) + displayCommand);
            }
            backgroundJobs.removeIf(job -> job.status.equals("Done"));
        }
        else if (commandName.equals("type")) {
            String target = parts.length > 1 ? parts[1] : "";
            if (checkIsBuiltin(target) || target.equals("exit")) {
                outStream.println(target + " is a shell builtin");
            } else {
                boolean found = false;
                String pathEnv = System.getenv("PATH");
                String[] dirs = pathEnv.split(java.util.regex.Pattern.quote(File.pathSeparator));
                for (String dir : dirs) {
                    File file = new File(dir, target);
                    if (file.exists() && file.isFile() && file.canExecute()) {
                        outStream.println(target + " is " + file.getAbsolutePath());
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    errStream.println(target + ": not found");
                }
            }
        }
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        String currentDirectory = System.getProperty("user.dir");
        ArrayList<BackgroundJob> backgroundJobs = new ArrayList<>();

        while (true) {
            reapBeforePrompt(backgroundJobs, System.out);

            System.out.print("$ ");
            if (!sc.hasNextLine()) {
                break;
            }
            String input = sc.nextLine();

            String[] rawParts = parseCommand(input);

            if (rawParts.length == 0) {
                continue;
            }

            boolean background = false;

            if (rawParts[rawParts.length - 1].equals("&")) {
                background = true;
                rawParts = java.util.Arrays.copyOf(rawParts, rawParts.length - 1);
            }

            if (rawParts.length == 0) {
                continue;
            }

            Redirection redirection = parseRedirection(rawParts);
            String[] parts = redirection.command;

            if (parts.length == 0) {
                continue;
            }

            String commandName = parts[0];

            if (commandName.equals("exit")) {
                break;
            }

            boolean hasPipe = false;
            for (String part : parts) {
                if (part.equals("|")) {
                    hasPipe = true;
                    break;
                }
            }

            if (hasPipe) {
                ArrayList<String[]> pipelineStages = new ArrayList<>();
                ArrayList<String> currentStage = new ArrayList<>();
                for (String token : parts) {
                    if (token.equals("|")) {
                        if (!currentStage.isEmpty()) {
                            pipelineStages.add(currentStage.toArray(new String[0]));
                            currentStage.clear();
                        }
                    } else {
                        currentStage.add(token);
                    }
                }
                if (!currentStage.isEmpty()) {
                    pipelineStages.add(currentStage.toArray(new String[0]));
                }

                try {
                    byte[] activePipelineBuffer = new byte[0];
                    ArrayList<ProcessBuilder> continuousExternalBuilders = new ArrayList<>();

                    for (int i = 0; i < pipelineStages.size(); i++) {
                        String[] stageParts = pipelineStages.get(i);
                        boolean isStageBuiltin = checkIsBuiltin(stageParts[0]);

                        if (isStageBuiltin) {
                            if (!continuousExternalBuilders.isEmpty()) {
                                activePipelineBuffer = runExternalPipelineBlock(
                                    continuousExternalBuilders, activePipelineBuffer, currentDirectory
                                );
                                continuousExternalBuilders.clear();
                            }

                            ByteArrayOutputStream baos = new ByteArrayOutputStream();
                            PrintStream ps = new PrintStream(baos);
                            executeBuiltin(stageParts, currentDirectory, backgroundJobs, ps, System.err);
                            ps.flush();
                            activePipelineBuffer = baos.toByteArray();
                        } else {
                            ProcessBuilder pb = new ProcessBuilder(stageParts);
                            pb.directory(new File(currentDirectory));
                            continuousExternalBuilders.add(pb);
                        }
                    }

                    if (!continuousExternalBuilders.isEmpty()) {
                        ProcessBuilder lastPb = continuousExternalBuilders.get(continuousExternalBuilders.size() - 1);

                        if (redirection.outputFile != null) {
                            File outFile = new File(redirection.outputFile);
                            lastPb.redirectOutput(redirection.outputAppend ? ProcessBuilder.Redirect.appendTo(outFile) : ProcessBuilder.Redirect.to(outFile));
                        } else if (!background) {
                            lastPb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        } else {
                            lastPb.redirectOutput(ProcessBuilder.Redirect.PIPE);
                        }

                        java.util.List<Process> activeProcesses = ProcessBuilder.startPipeline(continuousExternalBuilders);

                        if (activePipelineBuffer.length > 0) {
                            try (OutputStream os = activeProcesses.get(0).getOutputStream()) {
                                os.write(activePipelineBuffer);
                                os.flush();
                            }
                        }

                        if (background) {
                            Process lastProcess = activeProcesses.get(activeProcesses.size() - 1);
                            int assignedJobNumber = getSmallestAvailableJobNumber(backgroundJobs);
                            backgroundJobs.add(new BackgroundJob(assignedJobNumber, lastProcess.pid(), lastProcess, String.join(" ", parts)));
                            System.out.println("[" + assignedJobNumber + "] " + lastProcess.pid());
                        } else {
                            for (Process p : activeProcesses) {
                                p.waitFor();
                            }
                        }
                    } else {
                        PrintStream outStream = System.out;
                        FileOutputStream outFos = null;
                        if (redirection.outputFile != null) {
                            outFos = new FileOutputStream(redirection.outputFile, redirection.outputAppend);
                            outStream = new PrintStream(outFos);
                        }
                        outStream.write(activePipelineBuffer);
                        outStream.flush();
                        closeQuietly(outFos);
                    }
                }
                catch (IOException e) {
                    System.out.println("pipeline error: " + e.getMessage());
                }
                catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            else {
                boolean isBuiltin = checkIsBuiltin(commandName);

                if (isBuiltin) {
                    PrintStream outStream = System.out;
                    PrintStream errStream = System.err;
                    FileOutputStream outFos = null;
                    FileOutputStream errFos = null;

                    try {
                        if (redirection.outputFile != null) {
                            outFos = new FileOutputStream(redirection.outputFile, redirection.outputAppend);
                            outStream = new PrintStream(outFos);
                        }
                        if (redirection.errorFile != null) {
                            errFos = new FileOutputStream(redirection.errorFile, redirection.errorAppend);
                            errStream = new PrintStream(errFos);
                        }
                    }
                    catch (IOException e) {
                        System.out.println(commandName + ": " + e.getMessage());
                        continue;
                    }

                    if (commandName.equals("cd")) {
                        String path = parts.length > 1 ? parts[1] : "";
                        try {
                            File dir;
                            if (path.equals("~")) {
                                dir = new File(System.getenv("HOME"));
                            } else if (new File(path).isAbsolute()) {
                                dir = new File(path);
                            } else {
                                dir = new File(currentDirectory, path);
                            }

                            if (dir.exists() && dir.isDirectory()) {
                                currentDirectory = dir.getCanonicalPath();
                            } else {
                                errStream.println("cd: " + path + ": No such file or directory");
                            }
                        } catch (IOException e) {
                            errStream.println("cd: " + path + ": No such file or directory");
                        }
                    } else {
                        executeBuiltin(parts, currentDirectory, backgroundJobs, outStream, errStream);
                    }

                    outStream.flush();
                    errStream.flush();
                    closeQuietly(outFos);
                    closeQuietly(errFos);
                }
                else {
                    try {
                        ProcessBuilder pb = new ProcessBuilder(parts);
                        pb.directory(new File(currentDirectory));

                        if (redirection.outputFile != null) {
                            File outFile = new File(redirection.outputFile);
                            pb.redirectOutput(redirection.outputAppend ? ProcessBuilder.Redirect.appendTo(outFile) : ProcessBuilder.Redirect.to(outFile));
                        }
                        else {
                            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }

                        if (redirection.errorFile != null) {
                            File errFile = new File(redirection.errorFile);
                            pb.redirectError(redirection.errorAppend ? ProcessBuilder.Redirect.appendTo(errFile) : ProcessBuilder.Redirect.to(errFile));
                        }
                        else {
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }

                        Process process = pb.start();

                        if (background) {
                            int assignedJobNumber = getSmallestAvailableJobNumber(backgroundJobs);
                            backgroundJobs.add(new BackgroundJob(assignedJobNumber, process.pid(), process, String.join(" ", parts)));
                            System.out.println("[" + assignedJobNumber + "] " + process.pid());
                        }
                        else {
                            process.waitFor();
                        }
                    }
                    catch (IOException e) {
                        System.out.println(commandName + ": command not found");
                    }
                    catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }
        sc.close();
    }

    private static byte[] runExternalPipelineBlock(ArrayList<ProcessBuilder> builders, byte[] inputBytes, String currentDirectory) throws IOException, InterruptedException {
        for (ProcessBuilder pb : builders) {
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        }
        
        builders.get(builders.size() - 1).redirectOutput(ProcessBuilder.Redirect.PIPE);
        java.util.List<Process> processes = ProcessBuilder.startPipeline(builders);
        
        if (inputBytes.length > 0) {
            try (OutputStream os = processes.get(0).getOutputStream()) {
                os.write(inputBytes);
                os.flush();
            }
        }
        
        ByteArrayOutputStream capturedOutput = new ByteArrayOutputStream();
        try (InputStream is = processes.get(processes.size() - 1).getInputStream()) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = is.read(buf)) != -1) {
                capturedOutput.write(buf, 0, r);
            }
        }
        
        for (Process p : processes) {
            p.waitFor();
        }
        
        return capturedOutput.toByteArray();
    }
}