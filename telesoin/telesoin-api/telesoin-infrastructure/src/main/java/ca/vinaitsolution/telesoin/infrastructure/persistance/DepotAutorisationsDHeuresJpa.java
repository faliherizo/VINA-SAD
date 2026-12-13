package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des heures autorisées en allocation directe (addenda 1, Q27; Liquibase 214; ADR-0174, ADR-0229). Une
 * autorisation s'insère et ne se réécrit jamais; l'index unique de son remplacement garantit qu'une autorisation ne se
 * remplace qu'une fois — deux décisions concurrentes ne peuvent prétendre la suivre toutes deux : la seconde devient un
 * refus métier.
 */
@Repository
public class DepotAutorisationsDHeuresJpa implements DepotAutorisationsDHeures {

    private final AutorisationsDHeuresRepository autorisations;

    public DepotAutorisationsDHeuresJpa(AutorisationsDHeuresRepository autorisations) {
        this.autorisations = autorisations;
    }

    @Override
    @Transactional
    public void autoriser(AutorisationDHeures autorisation) {
        try {
            autorisations.saveAndFlush(AutorisationDHeuresJpa.de(autorisation));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-deja-remplacee",
                    "Cette autorisation est déjà remplacée : remplacez la plus récente.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AutorisationDHeures> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return autorisations.findByEtablissementAndUsagerIdOrderByValideDuAscInscriteLeAscIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()).stream().map(AutorisationDHeuresJpa::versDomaine)
                .toList();
    }
}
