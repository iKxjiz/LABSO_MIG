package com.labso.mig.shared.body;

import java.util.List;
import java.util.Map;

// Body della risposta a listdata: rilevazioni della rete e peer che la possiedono
public record RemoteResources(Map<String, List<String>> resources) {}
