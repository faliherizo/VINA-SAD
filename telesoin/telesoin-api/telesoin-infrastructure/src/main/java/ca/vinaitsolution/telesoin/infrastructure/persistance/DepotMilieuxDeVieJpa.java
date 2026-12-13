package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des milieux de vie déclarés (addenda 1, Q15; Liquibase 210; ADR-0172, ADR-0229). Une déclaration
 * s'insère et ne se réécrit jamais : la base, sur PostgreSQL, refuse toute mise à jour ou suppression hors destruction
 * sur instruction.
 */
@Repository
public class DepotMilieuxDeVieJpa implements DepotMilieuxDeVie {

    private final MilieuxDeVieRepository milieux;

    public DepotMilieuxDeVieJpa(MilieuxDeVieRepository milieux) {
        this.milieux = milieux;
    }

    @Override
    @Transactional
    public void declarer(MilieuDeVie milieu) {
        milieux.save(MilieuDeVieJpa.de(milieu));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MilieuDeVie> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return milieux.findByEtablissementAndUsagerIdOrderByDepuisAscDeclareLeAscIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()).stream().map(MilieuDeVieJpa::versDomaine).toList();
    }
}
