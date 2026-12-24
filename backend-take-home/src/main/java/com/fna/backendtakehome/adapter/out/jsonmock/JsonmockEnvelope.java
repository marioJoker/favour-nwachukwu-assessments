package com.fna.backendtakehome.adapter.out.jsonmock;

import java.util.List;

interface JsonmockEnvelope {

    List<?> data();

    Object error();
}
