package com.labso.mig.client;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class PeerServer implements Runnable {
    private final DataHandler dataHandler;
    private int localPort;

    public PeerServer(DataHandler dataHandler) {
        this.dataHandler = dataHandler;
    }

    @Override
    public void run() {
        // Avvia il server su una porta effimera libera
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            this.localPort = serverSocket.getLocalPort();
            System.out.println("P2P Server in ascolto sulla porta: " + this.localPort);

            while (!Thread.currentThread().isInterrupted()) {
                // Rimane in attesa bloccante del prossimo peer
                Socket peerSocket = serverSocket.accept();
                
                // Gestione sequenziale: elabora la richiesta PRIMA di accettare la successiva.
                // Le altre richieste si accodano naturalmente a livello TCP.
                PeerRequestHandler handler = new PeerRequestHandler(peerSocket, dataHandler);
                handler.run();
            }
        } catch (IOException e) {
            System.err.println("P2P Server interrotto: " + e.getMessage());
        }
    }

    public int getLocalPort() {
        return this.localPort;
    }
}