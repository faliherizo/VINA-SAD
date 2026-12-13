package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.ModeDeVerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperationAbsentes;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteurAbsent;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerSuspendu;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Réinitialiser le second facteur du compte de l'usager (US-645, ADR-0244) : le téléphone perdu, l'application
 * effacée. Le geste ramène le compte au mot de passe seul — un second facteur imposé sera réenrôlé à la connexion
 * suivante —, il n'a donc lieu qu'après une vérification d'identité : en personne, pièce avec photo attestée, ou par
 * les questions de récupération du titulaire, toutes répondues juste et comparées par la plateforme. Le mode de
 * vérification va au journal; les réponses, jamais.
 *
 * <p>Sous la permission d'inviter au portail ({@value AccesAuPortail#INVITER}) : c'est là, au dossier, que le
 * personnel tient le compte de l'usager. Aucun second facteur ne s'inscrit ici à la place du titulaire.
 */
public class ReinitialiserLeSecondFacteurDeLUsager {

    private final Sources sources;
    private final EmpreinteMotDePasse empreintes;
    private final Clock horloge;

    /** Ce que la réinitialisation lit et écrit. */
    public record Sources(DepotUsagers usagers, DepotComptes comptes, DepotSecondsFacteurs facteurs,
                          DepotQuestionsDeRecuperation questions) {
    }

    /** Les énoncés des questions du titulaire, à lui poser : jamais les réponses. */
    public record Enonces(List<String> enonces) {
    }

    /** Le second facteur réinitialisé, et sur quelle vérification. */
    public record Reinitialisation(ModeDeVerificationDIdentite verification) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "vérification d'identité : " + verification.name();
        }
    }

    public ReinitialiserLeSecondFacteurDeLUsager(Sources sources, EmpreinteMotDePasse empreintes, Clock horloge) {
        this.sources = sources;
        this.empreintes = empreintes;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_QUESTIONS_DE_L_USAGER)
    public Enonces enonces(ContexteAutorisation contexte, IdentifiantUsager usager) {
        CompteUtilisateur compte = exigerLeCompteActif(contexte, usager);
        return sources.questions().parCompte(compte.identifiant()).map(questions -> new Enonces(questions.enonces()))
                .orElseThrow(QuestionsDeRecuperationAbsentes::new);
    }

    /**
     * @throws ca.vinaitsolution.telesoin.domain.identite.IdentiteNonVerifiee pièce non attestée ou réponse fausse :
     *                                                                         l'essai faux est compté
     */
    @Journalise(ActeJournalise.REINITIALISER_LE_SECOND_FACTEUR_DE_L_USAGER)
    public Reinitialisation reinitialiser(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          VerificationDIdentite verification) {
        CompteUtilisateur compte = exigerLeCompteActif(contexte, usager);
        sources.facteurs().parCompte(compte.identifiant()).orElseThrow(SecondFacteurAbsent::new);
        Optional<QuestionsDeRecuperation> questions = verification.mode() == ModeDeVerificationDIdentite.EN_PERSONNE
                ? Optional.empty() : sources.questions().parCompte(compte.identifiant());
        try {
            verification.exiger(questions, empreintes, horloge.instant());
        } finally {
            questions.ifPresent(sources.questions()::enregistrer);
        }
        sources.facteurs().retirer(compte.identifiant());
        return new Reinitialisation(verification.mode());
    }

    private CompteUtilisateur exigerLeCompteActif(ContexteAutorisation contexte, IdentifiantUsager usager) {
        AccesAuPortail.exigerLaPermission(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        CompteUtilisateur compte = AccesAuPortail.compteDeLaFiche(sources.comptes(), contexte, usager)
                .orElseThrow(CompteDUsagerIntrouvable::new);
        if (!compte.estActif()) {
            throw new CompteDUsagerSuspendu();
        }
        return compte;
    }
}
