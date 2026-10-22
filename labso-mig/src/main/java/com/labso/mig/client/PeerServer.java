package com.labso.mig.client;

import java.util.concurrent.CountDownLatch;

public class PeerServer implements Runnable{
    private CountDownLatch serverAvailableLatch;
    private InputHandler inputHandler;

    public PeerServer(CountDownLatch serverAvailableLatch, InputHandler inputHandler) {
        this.serverAvailableLatch = serverAvailableLatch;
        this.inputHandler = inputHandler;
    }


    /**    (non-Javadoc)
     * Per Gabri, quando hai il server pronto devi liberare la latch
     * così receiver e inputhandler sanno che il peerserver è pronto
     * e l'inputhandler può mandare all'aggregator il necessario per
     * la propria configurazione
     */
    @Override 
    public void run() {
        //In questo modo, !!IN QUEST'ORDINE!!
        //inputHandler.setPeerServerPort(<latuaporta>);
        //serverAvailableLatch.countDown();
    }
}
