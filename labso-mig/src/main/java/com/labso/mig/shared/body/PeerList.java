package com.labso.mig.shared.body;
import java.util.List;

// Body della risposta a LIST_PEERS: gli altri peer attivi
public record PeerList(List<PeerAddress> peers) {}