package com.labso.mig.client;

import java.net.Socket;
import java.util.concurrent.CountDownLatch;

public class Client {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: java Client <host> <port>");
            return;
        }

        String host = args[0];
        int port = Integer.parseInt(args[1]);

        DataHandler dataHandler = new DataHandler();
        CountDownLatch initLatch = new CountDownLatch(1);

        try {
            Socket socket = new Socket(host, port);
            System.out.println("Connected to server");
            
            Thread inputHandler = 
                        new Thread(new InputHandler(socket, dataHandler, initLatch));
            Thread aggregatorReceiver = new Thread(
                        new AggregatorReceiver(socket, inputHandler, dataHandler, initLatch));

            inputHandler.start();
            aggregatorReceiver.start();

            try {
                inputHandler.join();
                aggregatorReceiver.join();
                socket.close();
                System.out.println("Socket closed.");
            } catch (InterruptedException e) {
                return;
            }

        } catch (Exception e) {
            System.err.println("Error while connecting to Aggregator: " + e);
            e.printStackTrace();
        }
    }
}
