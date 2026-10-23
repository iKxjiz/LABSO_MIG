package com.labso.mig.shared.body;

import java.util.List;
import java.util.Map;

/** Body della risposta a LIST_DATA: rilevazioni della rete e peer disponibili che le possiedono */
public record RemoteResources(Map<String, List<String>> resources) {}
