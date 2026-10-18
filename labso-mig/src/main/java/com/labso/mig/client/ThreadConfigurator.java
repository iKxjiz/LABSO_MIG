package com.labso.mig.client;

import java.net.Socket;
import java.util.concurrent.CountDownLatch;

public class ThreadConfigurator {
    private Socket socket;
    private DataHandler dataHandler;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;

    public ThreadConfigurator(Socket socket) {
        this.socket = socket;
        this.initLatch = new CountDownLatch(1);
        this.firstResourcesLatch = new CountDownLatch(1);
    }

    public Thread getInputHandler() {
        InputHandler inputHandler = new InputHandler(socket, dataHandler);
        inputHandler.setFirstResourcesLatch(firstResourcesLatch);
        inputHandler.setInitLatch(initLatch);
        return new Thread(inputHandler);
    }

    public Thread getAggregatorReceiver(Thread inputHandler) {
        AggregatorReceiver aggregatorReceiver = 
                new AggregatorReceiver(socket, inputHandler, dataHandler);
        aggregatorReceiver.setFirstResourcesLatch(firstResourcesLatch);
        aggregatorReceiver.setInitLatch(initLatch);
        return new Thread(aggregatorReceiver);
    }
    
}
