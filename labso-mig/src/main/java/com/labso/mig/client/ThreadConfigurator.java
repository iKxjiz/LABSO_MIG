package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;

/**
 * Classe configuratrice dei thread e dei meccanismi di sincronizzazione del client.
 * Inizializza la socket peer-aggregator, le istanze condivise e i CountDownLatch
 * necessari per sincronizzare l'avvio e la cooperazione tra i vari thread.
 */
public class ThreadConfigurator {
    private Socket socket;
    private PrintWriter aggregatorOut;
    private DataHandler dataHandler;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;
    private CountDownLatch serverAvailableLatch;

    private InputHandler localInputHandler;

    private PeerServer peerServerInstance;

    /**
     * Costruttore della classe ThreadConfigurator.
     * Inizializza il canale di output verso l'Aggregatore, l'istanza di DataHandler
     * e i latch di sincronizzazione.
     * 
     * @param socket il socket di connessione con l'Aggregatore.
     * @throws IOException in caso di errore nell'ottenere l'output stream dal socket.
     */
    public ThreadConfigurator(Socket socket) throws IOException {
        this.socket = socket;
        this.aggregatorOut = new PrintWriter(socket.getOutputStream(), true);
        this.dataHandler = new DataHandler();

        this.initLatch = new CountDownLatch(1);
        this.firstResourcesLatch = new CountDownLatch(1);
        this.serverAvailableLatch = new CountDownLatch(1);
    }

    /**
     * Crea e configura l'InputHandler associandovi i latch di sincronizzazione,
     * restituendolo incapsulato in un nuovo Thread.
     * 
     * @return il thread associato all'InputHandler.
     */
    public Thread getInputHandler() {
        InputHandler inputHandler = new InputHandler(aggregatorOut, dataHandler);
        inputHandler.setFirstResourcesLatch(firstResourcesLatch);
        inputHandler.setInitLatch(initLatch);
        inputHandler.setServerAvailableLatch(serverAvailableLatch);
        setInputHandler(inputHandler);
        return new Thread(inputHandler);
    }

    /**
     * Crea e configura l'AggregatorReceiver associandovi il canale di output, i latch
     * e il riferimento all'InputHandler, restituendolo incapsulato in un nuovo Thread.
     * 
     * @param inputHandler il thread dell'InputHandler da coordinare.
     * @return il thread associato all'AggregatorReceiver.
     */
    public Thread getAggregatorReceiver(Thread inputHandler) {
        AggregatorReceiver aggregatorReceiver = 
                new AggregatorReceiver(socket, inputHandler, dataHandler);
        aggregatorReceiver.setFirstResourcesLatch(firstResourcesLatch);
        aggregatorReceiver.setInitLatch(initLatch);
        aggregatorReceiver.setAggregatorOut(aggregatorOut);
        return new Thread(aggregatorReceiver);
    }

    /**
     * Crea e configura il PeerServer per la gestione delle richieste P2P in ingresso,
     * restituendolo incapsulato in un nuovo Thread.
     * 
     * @return il thread associato al PeerServer.
     */
    public Thread getPeerServer() {
        this.peerServerInstance = new PeerServer(dataHandler, serverAvailableLatch, localInputHandler);
        return new Thread(this.peerServerInstance);
    }

    /**
     * Metodo che permette di arrestare il server P2P locale chiudendone il socket.
     */
    public void stopPeerServer() {
        if (this.peerServerInstance != null) {
            this.peerServerInstance.stopServer();
        }
    }

    //---- ---- ----
    //---- Helpers ----
    //---- ---- ---- 
    /**
     * Metodo helper che memorizza il riferimento all'InputHandler locale.
     * 
     * @param inputHandler l'istanza di InputHandler da memorizzare.
     */
    private void setInputHandler(InputHandler inputHandler) {
        this.localInputHandler = inputHandler;
    }
}
