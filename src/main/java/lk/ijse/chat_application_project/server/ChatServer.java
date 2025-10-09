package lk.ijse.chat_application_project.server;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import lk.ijse.chat_application_project.client.ChatClient;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;

public class ChatServer {
    private static final int PORT = 3000; // Match client
    private static HashSet<ObjectOutputStream> writers = new HashSet<>();
    private boolean isRunning = false;
    private ServerSocket serverSocket;

    @FXML
    private TextArea txtServerStatus;
    @FXML
    private Button addClientBtn;

    @FXML
    public void initialize() {
        appendStatus("Server Initialized");
    }

    private void appendStatus(String message) {
        Platform.runLater(() -> txtServerStatus.appendText(message + "\n"));
    }

    @FXML
    public void btnAddClientOnAction(ActionEvent actionEvent) {
        if (!isRunning) {
            startServer();

            // Wait briefly to ensure server is ready before opening client
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {}
        }
        openClientWindow();
    }

    private void startServer() {
        isRunning = true;
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                appendStatus("Server started on port " + PORT);

                while (isRunning) {
                    Socket clientSocket = serverSocket.accept();
                    appendStatus("New client connected");

                    Thread clientThread = new Thread(new ClientHandler(clientSocket));
                    clientThread.start();
                }

            } catch (IOException e) {
                appendStatus("Server Error: " + e.getMessage());
            }
        }).start();
    }

    private void openClientWindow() {
        Platform.runLater(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/chat_client.fxml"));
                Scene scene = new Scene(loader.load());
                Stage stage = new Stage();
                stage.setTitle("Chat Client");
                stage.setScene(scene);
                stage.setResizable(false);

                // Close connection on window close
                ChatClient controller = loader.getController();
                stage.setOnCloseRequest(event -> controller.closeConnection());

                stage.show();
                appendStatus("Client window opened successfully");

            } catch (IOException e) {
                appendStatus("Error opening client window: " + e.getMessage());
                e.printStackTrace();
            }
        });
    }

    private class ClientHandler implements Runnable {
        private Socket socket;
        private ObjectInputStream in;
        private ObjectOutputStream out;
        private String clientName;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                out = new ObjectOutputStream(socket.getOutputStream());
                in = new ObjectInputStream(socket.getInputStream());

                // Request valid name
                while (true) {
                    out.writeObject("SUBMITNAME");
                    clientName = (String) in.readObject();
                    if (clientName != null && !clientName.trim().isEmpty()) {
                        break;
                    }
                    appendStatus("Invalid name from client, requesting again");
                }

                out.writeObject("NAMEACCEPTED");
                appendStatus("Client " + clientName + " connected");

                broadcast("TEXT " + clientName + " joined the chat");

                synchronized (writers) {
                    writers.add(out);
                }

                // Listen for messages
                while (true) {
                    Object message = in.readObject();
                    if (message == null) break;

                    if (message instanceof String) {
                        String text = (String) message;

                        // TIME command
                        if (text.equalsIgnoreCase("TIME")) {
                            String time = LocalTime.now().toString();
                            broadcast("TIME " + time);
                        }
                        // DATE command
                        else if (text.equalsIgnoreCase("DATE")) {
                            String date = LocalDate.now().toString();
                            broadcast("DATE " + date);
                        }
                        // Regular chat text
                        else {
                            broadcast("TEXT " + clientName + ": " + text);
                        }
                    }
                    // Image
                    else if (message instanceof byte[]) {
                        broadcastImage("IMAGE " + clientName, (byte[]) message);
                    }
                }

            } catch (IOException | ClassNotFoundException e) {
                appendStatus("Client " + clientName + " disconnected unexpectedly");
            } finally {
                if (clientName != null) {
                    appendStatus("Client " + clientName + " disconnected");
                    broadcast("TEXT " + clientName + " left the chat");
                }

                synchronized (writers) {
                    writers.remove(out);
                }

                try {
                    socket.close();
                } catch (IOException e) {
                    appendStatus("Error closing client socket: " + e.getMessage());
                }
            }
        }

        private void broadcast(String message) {
            synchronized (writers) {
                for (ObjectOutputStream writer : writers) {
                    try {
                        writer.writeObject(message);
                        writer.flush();
                    } catch (IOException e) {
                        appendStatus("Error broadcasting message...");
                    }
                }
            }
        }

        private void broadcastImage(String header, byte[] imageData) {
            synchronized (writers) {
                for (ObjectOutputStream writer : writers) {
                    try {
                        writer.writeObject(header);
                        writer.writeObject(imageData);
                        writer.flush();
                    } catch (IOException e) {
                        appendStatus("Error broadcasting image...");
                    }
                }
            }
        }
    }
}
