package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class PeerRequestHandler implements Runnable{
    private final Socket socket;
    private final DataHandler dataHandler;

    public PeerRequestHandler(Socket socket, DataHandler dataHandler) {
        this.socket = socket;
        this.dataHandler = dataHandler;
    }

    @Override
    public void run() {
        try (
            Scanner in = new Scanner(socket.getInputStream());
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            socket.setSoTimeout(5000);
            if (in.hasNextLine()) {
                // 1. Legge il nome della risorsa richiesta dal peer downloader
                String requestedResource = in.nextLine();
                printAsync("Received P2P request for resource: " + requestedResource);
                
                // 2. Cerca la risorsa nel DataHandler locale
                String content = dataHandler.getMeasurement(requestedResource);
                
                // 3. Se la risorsa è presente, invia il contenuto, altrimenti non invia nulla
                // (oppure potresti implementare un messaggio di errore se previsto dal protocollo)
                if (content != null) {
                    out.println(content);
                    printAsync("Resource " + requestedResource + " sent successfully.");
                } else {
                    printAsync("Resource " + requestedResource + " not found.");
                }
            }
        } catch (IOException e) {
            printAsyncError("Exception occurred during P2P transfer: " + e.getMessage());
        }
        finally {
            try {
                socket.close();
            } catch (IOException e) {
                // Ignore
            }
        }
    }

    // ---- Helpers ----
    private void printAsync(String message) {
        System.out.println("\n" + message);
        System.out.print("> ");
    }
    
    private void printAsyncError(String message) {
        System.err.println("\n" + message);
        System.out.print("> ");
    }
}
