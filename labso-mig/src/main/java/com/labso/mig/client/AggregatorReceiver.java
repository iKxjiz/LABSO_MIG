package com.labso.mig.client;

import java.io.IOException;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

import com.labso.mig.shared.Message;
import com.labso.mig.shared.Status;
import com.labso.mig.shared.body.AssignedId;

public class AggregatorReceiver implements Runnable {

    private Socket socket;
    private Thread sender;
    private DataHandler dataHandler;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;

    public AggregatorReceiver(Socket s, Thread sender, DataHandler dataHandler) {
        this.socket = s;
        this.sender = sender;
        this.dataHandler = dataHandler;
    }

    public void setInitLatch(CountDownLatch initLatch) {
        this.initLatch = initLatch;
    }
    
    public void setFirstResourcesLatch(CountDownLatch firstResourcesLatch) {
        this.firstResourcesLatch = firstResourcesLatch;
    }

    @Override
    public void run() {
        try {
            Scanner from = new Scanner(this.socket.getInputStream());
            while (true) {
                String response = from.nextLine();
                Message responseMessage = Message.fromJson(response);
                
                switch (responseMessage.getRequestType()) {
                    case PEER_INITIALIZATION -> {
                        handlePeerInitialization(responseMessage);
                    }
                    case ADD_RESOURCES -> {
                        handleAddResources(responseMessage);
                    }
                    default -> {
                        
                    }
                }

            }
        } catch (IOException e) {
            System.err.println("IOException caught: " + e);
            e.printStackTrace();
        } finally {
            this.sender.interrupt();
            System.out.println("Receiver closed.");
        }
    }

    private void handlePeerInitialization(Message responseMessage) throws IOException{
        boolean isInitalized = false;

        if (responseMessage.getStatus() == Status.OK) {
            AssignedId assignedId = responseMessage.getBody(AssignedId.class);
            String peerId = assignedId.peerId();
            dataHandler.initialize(peerId);
            isInitalized = true;
        } else {
            System.err.println("");
        }

        if (isInitalized) {
            initLatch.countDown();
        } else {
            throw new IOException("Peer was not initialized");
        }
    }

    private void handleAddResources(Message responseMessage) {
        if (responseMessage.getStatus() == Status.OK) {
            firstResourcesLatch.countDown();
        } else {
            //TODO
        }
    }
}

