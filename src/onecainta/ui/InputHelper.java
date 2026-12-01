package onecainta.ui;

import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Thin, defensive wrapper around {@link Scanner}.
 *
 * <p>Every console read goes through this class so a bad keystroke can never
 * crash the program: {@link #readInt(String, int, int)} re-prompts until the
 * value is inside the accepted range, and end-of-input is treated as "cancel"
 * instead of throwing.</p>
 */
public class InputHelper {

    private final Scanner sc;

    public InputHelper(Scanner sc) {
        this.sc = sc;
    }

    /** Reads a non-empty line. Returns "" when the input stream closes. */
    String readLine(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line;
            try {
                line = sc.nextLine();
            } catch (NoSuchElementException e) {
                return "";
            }
            if (line == null) return "";
            line = line.trim();
            if (!line.isEmpty()) return line;
            System.out.println("  ! Cannot be empty.");
        }
    }

    /** Reads an integer inside {@code [min, max]}, re-prompting on bad input. */
    int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String line;
            try {
                line = sc.nextLine();
            } catch (NoSuchElementException e) {
                return min;
            }
            try {
                int value = Integer.parseInt(line.trim());
                if (value >= min && value <= max) return value;
                System.out.println("  ! Enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  ! Invalid number.");
            }
        }
    }

    /** Yes/no confirmation. Returns false when the input stream closes. */
    boolean confirm(String prompt) {
        while (true) {
            System.out.print(prompt + " (y/n): ");
            String line;
            try {
                line = sc.nextLine().trim().toLowerCase();
            } catch (NoSuchElementException e) {
                return false;
            }
            if (line.equals("y") || line.equals("yes")) return true;
            if (line.equals("n") || line.equals("no")) return false;
            System.out.println("  ! Answer y or n.");
        }
    }
}
