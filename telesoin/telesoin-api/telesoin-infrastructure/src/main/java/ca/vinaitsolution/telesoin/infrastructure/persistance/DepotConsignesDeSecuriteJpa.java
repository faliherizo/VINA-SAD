package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des consignes de sécurité (critère 3.5, Liquibase 073; ADR-0229). Une consigne s'insère, puis se
 * retire une fois : la mise à jour ne touche que les colonnes du retrait, sous condition qu'il n'ait pas eu lieu
 * ({@link ConsigneDeSecuriteJpa}).
 */
@Repository
public class DepotConsignesDeSecuriteJpa implements DepotConsignesDeSecurite {

    private final ConsignesDeSecuriteRepository consignes;

    public DepotConsignesDeSecuriteJpa(ConsignesDeSecuriteRepository consignes) {
        this.consignes = consignes;
    }

    @Override
    @Transactional
    public void ajouter(ConsigneDeSecurite consigne) {
        consignes.save(ConsigneDeSecuriteJpa.de(consigne));
    }

    @Override
    @Transactional
    public void retirer(ConsigneDeSecurite retiree) {
        ConsigneDeSecurite.Retrait retrait = retiree.retrait()
                .orElseThrow(() -> new IllegalArgumentException("Seule une consigne retirée s'inscrit comme telle."));
        ConsigneDeSecuriteJpa enBase = consignes.findByIdentifiantAndEtablissement(retiree.identifiant(),
                retiree.etablissement().code()).filter(ligne -> !ligne.estRetiree())
                .orElseThrow(DepotConsignesDeSecuriteJpa::dejaRetiree);
        enBase.retirer(retrait);
        try {
            consignes.saveAndFlush(enBase);
        } catch (OptimisticLockingFailureException concurrente) {
            throw dejaRetiree();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConsigneDeSecurite> parIdentifiant(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                       UUID consigne) {
        return consignes.findByIdentifiantAndEtablissementAndUsagerId(consigne, contexte.etablissement().code(),
                usager.valeur()).map(ConsigneDeSecuriteJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsigneDeSecurite> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return consignes.findByEtablissementAndUsagerIdOrderByConsigneeADescIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()).stream().map(ConsigneDeSecuriteJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsigneDeSecurite> enVigueurPour(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers,
                                                  LocalDate jour) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        return consignes.enVigueur(contexte.etablissement().code(),
                usagers.stream().map(IdentifiantUsager::valeur).toList(), jour).stream()
                .map(ConsigneDeSecuriteJpa::versDomaine).toList();
    }

    private static RegleMetierViolee dejaRetiree() {
        return new RegleMetierViolee("refus.infrastructure.persistance.consigne-deja-retiree",
                "Cette consigne est déjà retirée.");
    }
}
