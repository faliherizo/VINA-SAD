package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Clock;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Verse chaque authentification au journal d'utilisation de l'établissement (devis 18.13), et son
 * motif au journal technique de sécurité.
 *
 * <p>Deux destinations parce que deux publics : le journal d'utilisation est celui que consulte
 * l'établissement, et dont les refus nourrissent la détection des refus répétés; le motif exact
 * (signature invalide, audience erronée…) sert à l'enquête technique et n'a pas sa place dans un
 * journal que lisent des gestionnaires. Le journal technique ne reçoit ni mot de passe ni jeton.
 *
 * <p>Une journalisation qui échoue n'empêche pas la décision : refuser une connexion parce que le
 * journal est indisponible transformerait une panne de journal en panne d'accès.
 */
@Component
public class JournalDesAuthentificationsAuJournal implements JournalDesAuthentifications {

    private static final Logger SECURITE = LoggerFactory.getLogger("telesoin.securite.authentification");

    private final DepotJournal depot;
    private final RegistreDesTentativesInconnues tentatives;
    private final Clock horloge;

    public JournalDesAuthentificationsAuJournal(DepotJournal depot, RegistreDesTentativesInconnues tentatives,
                                                Clock horloge) {
        this.depot = depot;
        this.tentatives = tentatives;
        this.horloge = horloge;
    }

    @Override
    public void compteInconnu(String identifiantSaisi, String voie, String motif) {
        try {
            String empreinte = tentatives.consigner(identifiantSaisi, voie, horloge.instant());
            SECURITE.warn("Authentification refusée — compte inconnu, empreinte {}, voie : {}, motif : {}", empreinte,
                    voie, motif);
        } catch (RuntimeException indisponible) {
            SECURITE.error("Registre des tentatives sur compte inconnu indisponible.", indisponible);
        }
    }

    @Override
    public void refus(IdentifiantEtablissement etablissement, String compte, String motif) {
        SECURITE.warn("Authentification refusée — établissement {}, compte {}, motif : {}", etablissement, compte,
                motif);
        consigner(etablissement, compte, false);
    }

    @Override
    public void reussite(IdentifiantEtablissement etablissement, String compte, String voie) {
        SECURITE.info("Authentification réussie — établissement {}, compte {}, voie : {}", etablissement, compte,
                voie);
        consigner(etablissement, compte, true);
    }

    @Override
    public void verrouillage(IdentifiantEtablissement etablissement, String compte, String motif) {
        SECURITE.warn("Verrouillage — établissement {}, compte {}, motif : {}", etablissement, compte, motif);
        consigner(etablissement, compte, ActeJournalise.VERROUILLER_UN_COMPTE, true);
    }

    @Override
    public void fermeture(IdentifiantEtablissement etablissement, String compte, String cause) {
        SECURITE.info("Session fermée — établissement {}, compte {}, cause : {}", etablissement, compte, cause);
        consigner(etablissement, compte, ActeJournalise.FERMER_SESSION, true);
    }

    private void consigner(IdentifiantEtablissement etablissement, String compte, boolean reussie) {
        consigner(etablissement, compte, ActeJournalise.OUVRIR_SESSION, reussie);
    }

    private void consigner(IdentifiantEtablissement etablissement, String compte, ActeJournalise acte,
                           boolean reussie) {
        try {
            depot.consigner(EntreeJournal.de(etablissement, compte, Set.of(), acte, null,
                    horloge.instant(), 0, reussie));
        } catch (RuntimeException indisponible) {
            SECURITE.error("Journal d'utilisation indisponible pour une authentification de l'établissement {}.",
                    etablissement, indisponible);
        }
    }
}
