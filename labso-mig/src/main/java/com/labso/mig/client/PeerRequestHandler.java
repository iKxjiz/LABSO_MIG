package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

/**
 * Gestore dedicato all'elaborazione di una singola richiesta P2P da parte di un peer.
 * Riceve il nome della risorsa richiesta, la recupera dal DataHandler e la invia al richiedente.
 */
public class PeerRequestHandler implements Runnable{
    private final Socket socket;
    private final DataHandler dataHandler;

    /**
     * Costruttore della classe PeerRequestHandler.
     * 
     * @param socket il socket della connessione TCP con il peer richiedente.
     * @param dataHandler il gestore delle misurazioni locali da cui prelevare i dati.
     */
    public PeerRequestHandler(Socket socket, DataHandler dataHandler) {
        this.socket = socket;
        this.dataHandler = dataHandler;
    }

    /**
     * Esegue la gestione della richiesta P2P leggendo la risorsa desiderata,
     * verificandone la presenza in modo thread-safe e trasmettendola al peer.
     */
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
    /**
     * Metodo helper per stampare messaggi informativi asincroni preservando il prompt.
     * 
     * @param message il messaggio da visualizzare.
     */
    private void printAsync(String message) {
        System.out.println("\n" + message);
        System.out.print("> ");
    }
    
    /**
     * Metodo helper per stampare messaggi di errore asincroni preservando il prompt.
     * 
     * @param message il messaggio di errore da visualizzare su standard error.
     */
    private void printAsyncError(String message) {
        System.err.println("\n" + message);
        System.out.print("> ");
    }
}
