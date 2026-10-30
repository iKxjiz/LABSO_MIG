package com.labso.mig.client;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;

public class PeerServer implements Runnable {
    private final DataHandler dataHandler;
    private int localPort;
    
    // Variabili per la sincronizzazione richieste dal collega
    private final CountDownLatch serverAvailableLatch;
    private final InputHandler inputHandler;

    // Variabile di istanza per permettere la chiusura asincrona
    private ServerSocket serverSocket;

    public PeerServer(DataHandler dataHandler, CountDownLatch serverAvailableLatch, InputHandler inputHandler) {
        this.dataHandler = dataHandler;
        this.serverAvailableLatch = serverAvailableLatch;
        this.inputHandler = inputHandler;
    }

    @Override
    public void run() {
        // Avvia il server su una porta effimera libera
        try {
            this.serverSocket = new ServerSocket(0);
            this.localPort = serverSocket.getLocalPort();
            System.out.println("P2P Server in ascolto sulla porta: " + this.localPort);

            // Passiamo la porta appena generata all'InputHandler
            this.inputHandler.setPeerServerPort(this.localPort);
            // Liberiamo la latch per far sbloccare il resto del sistema
            this.serverAvailableLatch.countDown();

            while (!Thread.currentThread().isInterrupted()) {
                // Rimane in attesa bloccante del prossimo peer
                Socket peerSocket = serverSocket.accept();
                
                // Gestione sequenziale: elabora la richiesta PRIMA di accettare la successiva.
                // Le altre richieste si accodano a livello TCP.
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

    // Sblocca la accept() chiudendo il socket e avvia l'arresto del thread
    public void stopServer(){
        if(this.serverSocket != null && !this.serverSocket.isClosed()){
            try{
                this.serverSocket.close();
            } catch(IOException e){ }
        }
    }
}