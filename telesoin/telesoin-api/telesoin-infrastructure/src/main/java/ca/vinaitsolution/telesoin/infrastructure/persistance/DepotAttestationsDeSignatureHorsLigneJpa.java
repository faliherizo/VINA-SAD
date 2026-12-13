package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.AttestationDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des attestations de notes signées hors ligne (ADR-0171, Liquibase 208; ADR-0229). Une note en a au
 * plus une — l'index unique de la base le garantit, et son refus devient un refus métier —, et elle ne se modifie
 * jamais.
 */
@Repository
public class DepotAttestationsDeSignatureHorsLigneJpa implements DepotAttestationsDeSignatureHorsLigne {

    private final AttestationsDeSignatureHorsLigneRepository attestations;

    public DepotAttestationsDeSignatureHorsLigneJpa(AttestationsDeSignatureHorsLigneRepository attestations) {
        this.attestations = attestations;
    }

    @Override
    @Transactional
    public void conserver(AttestationDeSignatureHorsLigne attestation) {
        try {
            attestations.saveAndFlush(AttestationDeSignatureHorsLigneJpa.de(attestation));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.infrastructure.tournee.note-deja-attestee",
                    "Cette note porte déjà l'attestation de sa signature hors ligne.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AttestationDeSignatureHorsLigne> deLaNote(IdentifiantEtablissement etablissement, UUID note) {
        return attestations.findByEtablissementAndNote(etablissement.code(), note)
                .map(AttestationDeSignatureHorsLigneJpa::versDomaine);
    }
}
