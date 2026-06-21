import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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

            String input = sc.nextLine();

            String[] parts = input.split(" ");

            String command = parts[0];

            if (command.equals("exit")) {
                break;
            }

            else if (command.equals("echo")) {
                if (parts.length > 1) {
                    System.out.println(
                        String.join(" ",
                            Arrays.copyOfRange(parts, 1, parts.length)
                        )
                    );
                } else {
                    System.out.println();
                }
            }

            else if (command.equals("type")) {

                if (parts.length > 1) {

                    String target = parts[1];

                    if (isBuiltin(target)) {
                        System.out.println(target + " is a shell builtin");
                    } else {

                        String path = findExecutable(target);

                        if (path != null) {
                            System.out.println(target + " is " + path);
                        } else {
                            System.out.println(target + ": not found");
                        }
                    }
                }
            }

            else {

                String executable = findExecutable(command);

                if (executable != null) {

                    List<String> cmd = new ArrayList<>();

                    cmd.add(executable);

                    for (int i = 1; i < parts.length; i++) {
                        cmd.add(parts[i]);
                    }

                    ProcessBuilder pb = new ProcessBuilder(cmd);

                    pb.inheritIO();

                    Process p = pb.start();

                    p.waitFor();

                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }

        sc.close();
    }
}