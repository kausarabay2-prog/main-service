package com.bitlab.main_service.dto;

import java.io.InputStream;

public record AttachmentDownload(String name, InputStream stream) {
}