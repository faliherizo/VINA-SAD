package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sceaux électroniques des actes de signature (Liquibase 134, ADR-0093; ADR-0229), en ajout seul : ce dépôt n'offre ni
 * modification ni suppression, et la base les refuse hors d'une destruction sur instruction.
 */
@Repository
public class DepotSceauxDeSignatureJpa implements DepotSceauxDeSignature {

    private final SceauxDeSignatureRepository sceaux;

    public DepotSceauxDeSignatureJpa(SceauxDeSignatureRepository sceaux) {
        this.sceaux = sceaux;
    }

    @Override
    @Transactional
    public void apposer(DossierDeSignature dossier, SceauElectronique sceau) {
        sceaux.save(SceauDeSignatureJpa.de(dossier, sceau));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, SceauElectronique> sceaux(IdentifiantEtablissement etablissement, UUID dossier) {
        return sceaux.duDossier(etablissement.code(), dossier).stream()
                .collect(Collectors.toUnmodifiableMap(SceauDeSignatureJpa::getId, SceauDeSignatureJpa::versDomaine));
    }
}
