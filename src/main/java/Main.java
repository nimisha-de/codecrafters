

import java.io.File;
import java.util.Arrays;
import java.util.Scanner;

public class Main {

    static boolean isBuiltin(String command) {
        return command.equals("exit")
                || command.equals("echo")
                || command.equals("type");
    }

    static String findExecutable(String command) {

        String path = System.getenv("PATH");

        if (path == null) {
            return null;
        }

        for (String dir : path.split(File.pathSeparator)) {

            File file = new File(dir, command);

            if (file.exists() && file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }

        return null;
    }

    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);

        while (true) {

            System.out.print("$ ");

            if (!sc.hasNextLine()) {
                break;
            }

            String input = sc.nextLine();

            if (input.isBlank()) {
                continue;
            }

            String[] parts = input.split(" ");
            String command = parts[0];

            if (command.equals("exit")) {
                break;
            }

            else if (command.equals("echo")) {

                if (parts.length > 1) {
                    System.out.println(
                            String.join(
                                    " ",
                                    Arrays.copyOfRange(parts, 1, parts.length)
                            )
                    );
                } else {
                    System.out.println();
                }
            }

            else if (command.equals("type")) {

                String target = parts[1];

                if (isBuiltin(target)) {
                    System.out.println(target + " is a shell builtin");
                } else {

                    String executable = findExecutable(target);

                    if (executable != null) {
                        System.out.println(target + " is " + executable);
                    } else {
                        System.out.println(target + ": not found");
                    }
                }
            }

            else {

                String executable = findExecutable(command);

                if (executable != null) {

                    ProcessBuilder pb = new ProcessBuilder(parts);

                    pb.inheritIO();

                    pb.start().waitFor();

                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }

        sc.close();
    }
} 