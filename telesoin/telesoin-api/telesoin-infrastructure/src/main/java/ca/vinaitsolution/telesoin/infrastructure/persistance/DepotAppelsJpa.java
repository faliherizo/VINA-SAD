package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.communication.DepotAppels;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance des sessions d'appel. */
@Repository
public class DepotAppelsJpa implements DepotAppels {

    private final Repositories.SessionAppelRepository appels;

    public DepotAppelsJpa(Repositories.SessionAppelRepository appels) {
        this.appels = appels;
    }

    @Override
    @Transactional
    public void enregistrer(SessionAppel session) {
        SessionAppelJpa entite = appels.findById(session.identifiant())
                .orElseGet(SessionAppelJpa::new);

        entite.setIdentifiant(session.identifiant());
        entite.setUsagerId(session.usager().valeur());
        entite.setEtablissement(session.etablissement().code());
        entite.setNatureValeurId(session.nature().valeur());
        entite.setAvecVideo(session.avecVideo());
        entite.setOuvertPar(session.ouvertPar());
        entite.setOuvertA(session.ouvertA());
        entite.setAlerteLiee(session.alerteLiee().orElse(null));
        entite.setEtat(session.etat());
        entite.setDemarreA(session.demarreA().orElse(null));
        entite.setTermineA(session.termineA().orElse(null));
        entite.getParticipants().clear();
        entite.getParticipants().addAll(session.participants());

        appels.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SessionAppel> appel(ContexteAutorisation contexte, UUID identifiant) {
        return appels.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DepotAppelsJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionAppel> appelsOuvertsDe(ContexteAutorisation contexte,
                                              IdentifiantUsager usager) {
        return appels.ouvertsDe(contexte.etablissement().code(), usager.valeur()).stream()
                .map(DepotAppelsJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionAppel> appelsOuvertsExpires(Instant maintenant, int lot) {
        return appels.ouvertsExpires(maintenant.minus(SessionAppel.DELAI_DE_REPONSE),
                        org.springframework.data.domain.Limit.of(lot)).stream()
                .map(DepotAppelsJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionAppel> appelsEnCoursAbandonnes(Instant maintenant, int lot) {
        return appels.enCoursAbandonnes(maintenant.minus(SessionAppel.DUREE_MAXIMALE),
                        org.springframework.data.domain.Limit.of(lot)).stream()
                .map(DepotAppelsJpa::versDomaine).toList();
    }
    @Override
    @Transactional(readOnly = true)
    public Page<SessionAppel> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                                         Pagination pagination) {
        var resultat = appels.findByEtablissementAndUsagerIdOrderByOuvertADesc(
                contexte.etablissement().code(), usager.valeur(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(resultat.getContent().stream().map(DepotAppelsJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public CompteursAppels compteurs(ContexteAutorisation contexte, Instant depuis) {
        String etablissement = contexte.etablissement().code();
        List<Object[]> lignes = appels.compteurs(etablissement, depuis);

        long ouverts = 0;
        long aboutis = 0;
        long manques = 0;
        if (!lignes.isEmpty()) {
            Object[] ligne = lignes.getFirst();
            ouverts = nombre(ligne[0]);
            aboutis = nombre(ligne[1]);
            manques = nombre(ligne[2]);
        }

        Duration total = Duration.ZERO;
        for (Object[] duree : appels.dureesAbouties(etablissement, depuis)) {
            total = total.plus(Duration.between((Instant) duree[0], (Instant) duree[1]));
        }

        return new CompteursAppels(ouverts, aboutis, manques, total);
    }

    private static long nombre(Object valeur) {
        return valeur == null ? 0 : ((Number) valeur).longValue();
    }

    private static SessionAppel versDomaine(SessionAppelJpa entite) {
        return SessionAppel.reconstituer(entite.getIdentifiant(),
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                new IdentifiantValeur(entite.getNatureValeurId()),
                entite.isAvecVideo(), entite.getOuvertPar(), entite.getOuvertA(),
                entite.getAlerteLiee(),
                new SessionAppel.EtatPersisteAppel(entite.getEtat(), entite.getParticipants(),
                        entite.getDemarreA(), entite.getTermineA()));
    }
}
