package com.labso.mig.shared.body;
import java.util.List;

/** Body della risposta a LIST_PEERS: gli altri peer connessi */
public record PeerList(List<PeerAddress> peers) {}