package com.labso.mig.client;

import java.net.Socket;
import java.util.concurrent.CountDownLatch;

public class ThreadConfigurator {
    private Socket socket;
    private DataHandler dataHandler;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;
    private CountDownLatch serverAvailableLatch;

    private InputHandler localInputHandler;

    private PeerServer peerServerInstance;

    public ThreadConfigurator(Socket socket) {
        this.socket = socket;
        this.dataHandler = new DataHandler();

        this.initLatch = new CountDownLatch(1);
        this.firstResourcesLatch = new CountDownLatch(1);
        this.serverAvailableLatch = new CountDownLatch(1);
    }

    public Thread getInputHandler() {
        InputHandler inputHandler = new InputHandler(socket, dataHandler);
        inputHandler.setFirstResourcesLatch(firstResourcesLatch);
        inputHandler.setInitLatch(initLatch);
        inputHandler.setServerAvailableLatch(serverAvailableLatch);
        setInputHandler(inputHandler);
        return new Thread(inputHandler);
    }

    public Thread getAggregatorReceiver(Thread inputHandler) {
        AggregatorReceiver aggregatorReceiver = 
                new AggregatorReceiver(socket, inputHandler, dataHandler);
        aggregatorReceiver.setFirstResourcesLatch(firstResourcesLatch);
        aggregatorReceiver.setInitLatch(initLatch);
        return new Thread(aggregatorReceiver);
    }

    public Thread getPeerServer() {
        this.peerServerInstance = new PeerServer(dataHandler, serverAvailableLatch, localInputHandler);
        return new Thread(this.peerServerInstance);
    }

    public void stopPeerServer() {
        if (this.peerServerInstance != null) {
            this.peerServerInstance.stopServer();
        }
    }

    //---- ---- ----
    //---- Helpers ----
    //---- ---- ---- 
    private void setInputHandler(InputHandler inputHandler) {
        this.localInputHandler = inputHandler;
    }
}
