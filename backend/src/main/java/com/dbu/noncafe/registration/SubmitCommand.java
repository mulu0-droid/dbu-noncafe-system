package com.dbu.noncafe.registration;

import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public record SubmitCommand(String network, String phone, String bankAccountNumber, String termsVersion,
                            String idempotencyKey, List<MultipartFile> documents) {}
