import java.io.File;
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

        String[] directories = path.split(File.pathSeparator);

        for (String dir : directories) {

            File file = new File(dir, command);

            if (file.exists() && file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }

        return null;
    }

    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);

        while (true) {

            System.out.print("$ ");

            String input = sc.nextLine();

            if (input.equals("exit")) {
                break;
            }

            else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            }

            else if (input.startsWith("type ")) {

                String command = input.substring(5);

                if (isBuiltin(command)) {
                    System.out.println(command + " is a shell builtin");
                } else {

                    String path = findExecutable(command);

                    if (path != null) {
                        System.out.println(command + " is " + path);
                    } else {
                        System.out.println(command + ": not found");
                    }
                }
            }

            else {
                System.out.println(input + ": command not found");
            }
        }

        sc.close();
    }
}