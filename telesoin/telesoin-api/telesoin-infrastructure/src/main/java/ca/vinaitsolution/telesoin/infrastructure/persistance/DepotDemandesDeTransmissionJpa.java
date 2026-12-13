package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.Remise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des demandes de transmission (FONC-S04; ADR-0229). Les termes d'une demande ne changent jamais après sa
 * consignation; seule la remise s'y inscrit, une fois, et la base refuse une remise partielle (contrainte
 * {@code ck_demande_remise_complete}).
 */
@Repository
public class DepotDemandesDeTransmissionJpa implements DepotDemandesDeTransmission {

    private final DemandesDeTransmissionRepository demandes;

    public DepotDemandesDeTransmissionJpa(DemandesDeTransmissionRepository demandes) {
        this.demandes = demandes;
    }

    /**
     * Inscrit la remise d'une demande consignée qui n'en a pas; sinon consigne la demande. Une demande déjà remise
     * n'est jamais réécrite : la consigner de nouveau heurte sa clé.
     */
    @Override
    @Transactional
    public void enregistrer(DemandeDeTransmission demande) {
        Consignation consignation = demande.consignation();
        Optional<Remise> remise = demande.remise();
        int remises = demandes.remettre(consignation.identifiant(), consignation.etablissement().code(),
                remise.map(Remise::paquet).orElse(null), remise.map(Remise::remiseA).orElse(null),
                remise.map(faite -> faite.empreinte().valeur()).orElse(null));
        if (remises == 0) {
            demandes.saveAndFlush(DemandeDeTransmissionJpa.de(demande));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DemandeDeTransmission> trouver(IdentifiantEtablissement etablissement, UUID identifiant) {
        return demandes.findByEtablissementAndId(etablissement.code(), identifiant)
                .map(DemandeDeTransmissionJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeDeTransmission> lister(IdentifiantEtablissement etablissement) {
        return demandes.findByEtablissementOrderByRecueLeDescConsigneeADesc(etablissement.code()).stream()
                .map(DemandeDeTransmissionJpa::versDomaine).toList();
    }
}
