package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelTenu;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelsTenus;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les appels tenus avec un usager, lus pour le suivi du réalisé (port {@link AppelsTenus}, du côté des
 * communications), et les liens entre occurrences et appels (critère 5.8; ADR-0074, Liquibase 116; ADR-0229), en
 * ajout seul.
 */
@Repository
public class AppelsDesOccurrencesJpa implements AppelsTenus, DepotLiensDAppel {

    private final AppelsTenusRepository appels;
    private final LiensDAppelRepository liens;

    public AppelsDesOccurrencesJpa(AppelsTenusRepository appels, LiensDAppelRepository liens) {
        this.appels = appels;
        this.liens = liens;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppelTenu> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, Intervalle periode) {
        return appels.deLUsager(contexte.etablissement().code(), usager.valeur(), periode.debut(), periode.fin())
                .stream().map(lu -> new AppelTenu(lu.identifiant(), new IdentifiantUsager(lu.usager()), lu.ouvertA(),
                        Optional.ofNullable(lu.demarreA()), Optional.ofNullable(lu.termineA()), lu.avecVideo()))
                .toList();
    }

    @Override
    @Transactional
    public void lier(LienDAppel lien) {
        liens.lier(lien);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LienDAppel> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
        return liens.findByEtablissementAndOccurrenceOrderByRelieLeAscAppelAsc(contexte.etablissement().code(),
                occurrence).stream().map(LienAppelOccurrenceJpa::versDomaine).toList();
    }
}
