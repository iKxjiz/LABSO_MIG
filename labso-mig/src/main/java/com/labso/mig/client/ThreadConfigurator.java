package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;

public class ThreadConfigurator {
    private Socket socket;
    private PrintWriter aggregatorOut;
    private DataHandler dataHandler;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;
    private CountDownLatch serverAvailableLatch;

    private InputHandler localInputHandler;

    private PeerServer peerServerInstance;

    public ThreadConfigurator(Socket socket) throws IOException {
        this.socket = socket;
        this.aggregatorOut = new PrintWriter(socket.getOutputStream(), true);
        this.dataHandler = new DataHandler();

        this.initLatch = new CountDownLatch(1);
        this.firstResourcesLatch = new CountDownLatch(1);
        this.serverAvailableLatch = new CountDownLatch(1);
    }

    public Thread getInputHandler() {
        InputHandler inputHandler = new InputHandler(aggregatorOut, dataHandler);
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
        aggregatorReceiver.setAggregatorOut(aggregatorOut);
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
