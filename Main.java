
public class Main {

    public static void main(String[] args) {
        try {
            terminal.iniciar(args);
        } catch (Exception error) {
            System.out.println("Error: " + error.getMessage());
        }
    }
}
