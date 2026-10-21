package com.labso.mig.shared.body;

/** Body della risposta a DOWNLOAD_REQUEST e DOWNLOAD_FAILED: peer da cui scaricare */
public record DownloadSource(PeerAddress peer) {}
