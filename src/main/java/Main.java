import java.io.File;
import java.util.Arrays;
import java.util.Scanner;

public class Main {

    static boolean isBuiltin(String command) {
        return command.equals("exit")
                || command.equals("echo")
                || command.equals("type");
    }

    static
    
