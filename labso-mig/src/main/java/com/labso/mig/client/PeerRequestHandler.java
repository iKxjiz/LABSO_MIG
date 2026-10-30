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
            if (in.hasNextLine()) {
                // 1. Legge il nome della risorsa richiesta dal peer downloader
                String requestedResource = in.nextLine();
                System.out.println("Ricevuta richiesta P2P per la risorsa: " + requestedResource);
                
                // 2. Cerca la risorsa nel DataHandler locale
                String content = dataHandler.getMeasurement(requestedResource);
                
                // 3. Se la risorsa è presente, invia il contenuto, altrimenti non invia nulla
                // (oppure potresti implementare un messaggio di errore se previsto dal protocollo)
                if (content != null) {
                    out.println(content);
                    System.out.println("Risorsa " + requestedResource + " inviata con successo.");
                } else {
                    System.out.println("Risorsa " + requestedResource + " non trovata localmente.");
                }
            }
        } catch (IOException e) {
            System.err.println("Errore durante il trasferimento P2P: " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                // Ignore
            }
        }
    }
}
