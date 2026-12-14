package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.SituationDeLUsager;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Function;

/**
 * Les représentations, hors de toute requête (US-646, ADR-0263), chaque jour et pour chaque établissement :
 *
 * <ul>
 *   <li>une revue qui entre dans le préavis — ou une échéance passée sans revue quand l'établissement maintient
 *       l'accès — fait aviser l'équipe, une fois;</li>
 *   <li>une échéance passée sans revue met fin à la représentation, si l'établissement retire alors l'accès (DYN-05,
 *       vrai par défaut; Q-638c);</li>
 *   <li>l'usager qui atteint le seuil d'âge fait aviser l'équipe, une fois, de chaque représentation liée à la minorité;
 *       elle prend fin seulement si l'établissement ne maintient pas l'accès du parent (DYN-05, maintenu par défaut :
 *       aucun basculement automatique; Q-638b).</li>
 * </ul>
 *
 * Les représentations qui attendent l'activation de leur invitation n'ont pas encore de consentement : rien n'y est
 * décidé.
 */
public class TraiterLesRepresentations {

    private final Sources sources;
    private final SituationsDesUsagers situations;
    private final AvisALEquipe avis;

    /** Ce que le traitement lit et écrit. */
    public record Sources(DepotRepresentations representations, DepotUsagers usagers,
                          DepotConsentements consentements, DepotInvitationsAuPortailDeLUsager invitations,
                          ConsulterLesReferentiels referentiels) {
    }

    /** Ce qu'un passage a fait : les avis de revue, les représentations terminées, les avis de seuil. */
    public record Bilan(int avisDeRevue, int terminees, int avisDeSeuil) {

        Bilan plus(Bilan autre) {
            return new Bilan(avisDeRevue + autre.avisDeRevue, terminees + autre.terminees,
                    avisDeSeuil + autre.avisDeSeuil);
        }
    }

    private static final Bilan RIEN = new Bilan(0, 0, 0);

    public TraiterLesRepresentations(Sources sources, SituationsDesUsagers situations, AvisALEquipe avis) {
        this.sources = sources;
        this.situations = situations;
        this.avis = avis;
    }

    public Bilan traiter(IdentifiantEtablissement etablissement) {
        ContexteAutorisation systeme = ContexteAutorisation.systeme(etablissement);
        Passage passage = new Passage(systeme, situations.politique(etablissement), situations.geste(systeme),
                sources.referentiels().resolveur(etablissement, QualiteDeRepresentation.REFERENTIEL));
        return sources.representations().enVigueur(systeme).stream()
                .filter(representation -> representation.lien().compte().isPresent())
                .map(representation -> traiter(passage, representation))
                .reduce(RIEN, Bilan::plus);
    }

    /** Le contexte, la politique, le geste du système et les qualités d'un passage. */
    private record Passage(ContexteAutorisation systeme, PolitiqueDeRepresentation politique, GesteDuPersonnel geste,
                           Function<IdentifiantValeur, ValeurDeReferentiel> qualites) {
    }

    private Bilan traiter(Passage passage, Representation representation) {
        EtatDeLaRepresentation etat = representation.etatLe(passage.geste().jour(),
                passage.politique().preavisDeRevueEnJours());
        if (etat == EtatDeLaRepresentation.REVUE_ECHUE && passage.politique().retraitALEcheance()) {
            terminer(passage, representation, MotifDeFinDeRepresentation.ECHEANCE_DE_REVUE_DEPASSEE);
            aviser(passage, representation, AvisALEquipe.Nature.REPRESENTATION_ECHUE);
            return new Bilan(0, 1, 0);
        }
        Bilan revue = aviserDeLaRevue(passage, representation, etat);
        return revue.plus(traiterLeSeuil(passage, representation));
    }

    private Bilan aviserDeLaRevue(Passage passage, Representation representation, EtatDeLaRepresentation etat) {
        boolean aReviser = etat == EtatDeLaRepresentation.A_REVISER || etat == EtatDeLaRepresentation.REVUE_ECHUE;
        if (!aReviser || representation.avis().revueLe().isPresent()) {
            return RIEN;
        }
        representation.noterLAvisDeRevue(passage.geste().le());
        sources.representations().enregistrer(representation);
        aviser(passage, representation, AvisALEquipe.Nature.REVUE_A_FAIRE);
        return new Bilan(1, 0, 0);
    }

    private Bilan traiterLeSeuil(Passage passage, Representation representation) {
        QualiteDeRepresentation qualite = QualiteDeRepresentation.de(passage.qualites().apply(representation.qualite()));
        if (!qualite.lieeALaMinorite() || representation.avis().seuilLe().isPresent()) {
            return RIEN;
        }
        SituationDeLUsager situation = sources.usagers().parIdentifiant(passage.systeme(), representation.usager())
                .map(fiche -> situations.de(passage.systeme(), fiche)).orElse(null);
        if (situation == null || situation.sousLeSeuil()) {
            return RIEN;
        }
        representation.noterLAvisDeSeuil(passage.geste().le());
        boolean maintenue = AccesAuDossier.laQualiteRepresente(situation, true,
                passage.politique().accesDuParentApresLeSeuil());
        if (maintenue) {
            sources.representations().enregistrer(representation);
        } else {
            terminer(passage, representation, MotifDeFinDeRepresentation.SEUIL_D_AGE_ATTEINT);
        }
        aviser(passage, representation, AvisALEquipe.Nature.SEUIL_D_AGE_ATTEINT);
        return new Bilan(0, maintenue ? 0 : 1, 1);
    }

    private void terminer(Passage passage, Representation representation, MotifDeFinDeRepresentation motif) {
        new FinDesRepresentations(sources.representations(), sources.consentements(), sources.invitations())
                .terminer(passage.systeme(), representation, motif, passage.geste());
    }

    /** Le fait d'un avis : la représentation, la nature, l'échéance — un même avis ne s'ouvre pas deux fois. */
    private void aviser(Passage passage, Representation representation, AvisALEquipe.Nature nature) {
        UUID fait = UUID.nameUUIDFromBytes((representation.identifiant() + ":" + nature + ":"
                + representation.echeanceDeRevue()).getBytes(StandardCharsets.UTF_8));
        avis.aviser(passage.systeme(), new AvisALEquipe.Avis(representation.usager(), nature, fait,
                representation.designation().par(), passage.geste().jour().plusDays(
                        passage.politique().preavisDeRevueEnJours())));
    }
}
