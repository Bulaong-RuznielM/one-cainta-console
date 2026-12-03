package onecainta;

import java.util.Scanner;

import onecainta.ui.ConcernApp;
import onecainta.ui.InputHelper;

/**
 * Entry point for One Cainta Console.
 *
 * <p>Wires the console input helper to the application object and starts the
 * session loop.</p>
 */
public class Main {

    public static void main(String[] args) {
        InputHelper in = new InputHelper(new Scanner(System.in));
        new ConcernApp(in).run();
    }
}
