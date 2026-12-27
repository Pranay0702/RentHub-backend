package com.rentHub.shared.config;

import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.VerificationRequestRepository;
import com.rentHub.lease.repository.LeaseAgreementRepository;
import com.rentHub.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Earlier versions saved identity documents and lease PDFs under the public /uploads folder.
 * This moves them to private storage and updates the database. Does nothing once they are moved.
 */
@Component
@RequiredArgsConstructor
public class PrivateDocumentMigration implements ApplicationRunner {

    private static final String PUBLIC = "/uploads/";

    private final VerificationRequestRepository verificationRequestRepository;
    private final LandlordProfileRepository landlordProfileRepository;
    private final LeaseAgreementRepository leaseAgreementRepository;
    private final FileStorageService storage;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        verificationRequestRepository.findByDocumentUrlStartingWith(PUBLIC)
                .forEach(r -> r.setDocumentUrl(storage.moveToPrivate(r.getDocumentUrl())));
        landlordProfileRepository.findByVerificationDocumentStartingWith(PUBLIC)
                .forEach(p -> p.setVerificationDocument(storage.moveToPrivate(p.getVerificationDocument())));
        leaseAgreementRepository.findByDocumentUrlStartingWith(PUBLIC)
                .forEach(l -> l.setDocumentUrl(storage.moveToPrivate(l.getDocumentUrl())));
    }
}
