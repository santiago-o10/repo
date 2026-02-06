
import java.io.*;
import java.net.*;
import java.util.Scanner;

// Cliente simple para conectar con el servidor y enviar comandos por consola
public class GameClient {
    public static void main(String[] args) throws IOException {
        String host = "localhost";
        int port = 5000;

        // try-with-resources: se cierran automáticamente socket, streams y scanner
        try (Socket socket = new Socket(host, port);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
             Scanner sc = new Scanner(System.in)) {

            // Hilo lector que imprime todo lo que venga del servidor
            new Thread(() -> {
                in.lines().forEach(s -> System.out.println("[SERVER] " + s));
            }).start();

            // Pedir nombre al usuario y enviarlo
            System.out.print("Tu nombre: ");
            out.println("NAME:" + sc.nextLine());

            // Menú de selección de personaje y envío
            System.out.println("Selecciona tu personaje:\n1. Vampiro\n2. Mago\n3. Caballero");
            System.out.print("Opción (1-3): ");
            String personaje = switch (sc.nextLine().trim()) {
                case "1" -> "Vampiro";
                case "2" -> "Mago";
                case "3" -> "Caballero";
                default -> "Caballero";
            };
            out.println("CHARACTER:" + personaje);

            // Bucle principal: leer comandos del usuario y enviarlos
            while (true) {
                System.out.print("Comando (ATTACK/STATUS/EXIT/HEAL): ");
                String cmd = sc.nextLine().trim();
                if (cmd.equalsIgnoreCase("EXIT")) break;
                out.println(cmd);
            }
        }
    }
}
