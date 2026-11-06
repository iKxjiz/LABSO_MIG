package com.labso.mig.client;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;

/**
 * Server TCP del nodo peer per l'ascolto e la gestione delle richieste P2P.
 * Accetta sequenzialmente connessioni da altri peer per il trasferimento dati.
 */
public class PeerServer implements Runnable {
    private final DataHandler dataHandler;
    private int localPort;
    
    // Variabili per la sincronizzazione richieste dal collega
    private final CountDownLatch serverAvailableLatch;
    private final InputHandler inputHandler;

    // Variabile di istanza per permettere la chiusura asincrona
    private ServerSocket serverSocket;

    /**
     * Costruttore della classe PeerServer.
     * 
     * @param dataHandler il gestore delle misurazioni locali.
     * @param serverAvailableLatch latch per sincronizzare la disponibilità del server P2P.
     * @param inputHandler gestore dell'input a cui notificare la porta assegnata.
     */
    public PeerServer(DataHandler dataHandler, CountDownLatch serverAvailableLatch, InputHandler inputHandler) {
        this.dataHandler = dataHandler;
        this.serverAvailableLatch = serverAvailableLatch;
        this.inputHandler = inputHandler;
    }

    /**
     * Avvia il server P2P aprendo un ServerSocket su una porta effimera.
     * Notifica la porta all'InputHandler, sblocca il latch di disponibilità
     * e gestisce in ciclo sequenziale le connessioni in arrivo.
     */
    @Override
    public void run() {
        // Avvia il server su una porta effimera libera
        try {
            this.serverSocket = new ServerSocket(0);
            this.localPort = serverSocket.getLocalPort();
            System.out.println("P2P Server ready on port: " + this.localPort);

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
            System.err.println("P2P Server interrupted: " + e.getMessage());
        }
    }

    /**
     * Metodo che permette di ottenere la porta locale su cui il server P2P è in ascolto.
     * 
     * @return la porta TCP locale.
     */
    public int getLocalPort() {
        return this.localPort;
    }

    /**
     * Metodo che si occupa di chiudere il ServerSocket per sbloccare la accept()
     * e consentire l'arresto del server P2P.
     */
    // Sblocca la accept() chiudendo il socket e avvia l'arresto del thread
    public void stopServer(){
        if(this.serverSocket != null && !this.serverSocket.isClosed()){
            try{
                this.serverSocket.close();
            } catch(IOException e){ }
        }
    }
}