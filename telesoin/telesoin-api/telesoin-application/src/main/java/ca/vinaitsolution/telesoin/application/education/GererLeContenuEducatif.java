package ca.vinaitsolution.telesoin.application.education;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.education.DepotEducation;
import ca.vinaitsolution.telesoin.domain.education.FicheEducative;
import ca.vinaitsolution.telesoin.domain.education.RemiseFiche;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Bibliothèque de contenu éducatif et remise aux usagers (section 8 et 10.4 de l'avis).
 *
 * <p>Décision d'architecture AD-23 : la fiche est versionnée, et la remise porte le numéro de
 * version. On peut donc répondre, quatorze mois plus tard, à la question « qu'a-t-on exactement dit à
 * cet usager le 12 mars ? » — question qu'une bibliothèque modifiable sur place rendrait sans réponse.
 *
 * <p>La remise n'emprunte aucun canal externe : la fiche apparaît dans l'espace de l'usager. C'est la
 * même position qu'en messagerie (AD-20), pour la même raison — le contenu de santé ne transite pas
 * par une infrastructure tierce.
 *
 * <p><strong>Portée</strong> (FONC-T01). Remettre une fiche et lire celles d'un usager touchent son
 * dossier : à un rôle limité à l'équipe, ils ne s'ouvrent que sur les usagers de ses équipes. La
 * bibliothèque, elle, appartient à l'établissement et ne relève d'aucun usager. Le module ne requiert
 * pas la télésurveillance, où se lit l'équipe d'un usager : il passe par le port
 * {@link PorteeDAccesAuDossier}.
 */
public class GererLeContenuEducatif {

    private final DepotEducation depot;
    private final PorteeDAccesAuDossier portee;
    private final Clock horloge;

    public GererLeContenuEducatif(DepotEducation depot, PorteeDAccesAuDossier portee, Clock horloge) {
        this.depot = depot;
        this.portee = portee;
        this.horloge = horloge;
    }

    public record CommandePublication(String code, String titre, String resume, String contenu,
                                      String langue) {
    }

    public record VueFiche(String code, int numeroVersion, String titre, String resume,
                           String contenu, String langue, Instant publieeA, String publieePar) {
    }

    /**
     * Une fiche remise, <strong>avec son texte</strong>.
     *
     * <p>Le texte manquait, et l'oubli se voyait mal : la liste montrait un titre et un résumé, et
     * aucune route ne permettait à l'usager d'en lire davantage — la bibliothèque est réservée à
     * ceux qui publient. La plateforme remettait donc des fiches que personne ne pouvait lire.
     *
     * <p>Le texte voyage avec la liste plutôt que derrière un second appel : il est déjà chargé
     * pour en tirer le titre, les remises se comptent par unités, et l'application du domicile le
     * conserve ainsi hors connexion — ce qui est précisément le moment où l'on relit une consigne.
     */
    public record VueRemise(String identifiant, String codeFiche, int numeroVersion, String titre,
                            String resume, String contenu, Instant remiseA, Instant lueA) {
    }

    @Journalise(ActeJournalise.PUBLIER_FICHE_EDUCATIVE)
    public int publier(ContexteAutorisation contexte, CommandePublication commande) {
        contexte.exigerPermission("education.fiches.publier", Role.ROLE_TS_PILOTAGE);

        int numero = depot.prochainNumeroDeVersion(contexte, commande.code());
        FicheEducative fiche = new FicheEducative(commande.code(), numero, contexte.etablissement(),
                commande.titre(), commande.resume(), commande.contenu(), commande.langue(),
                horloge.instant(), contexte.identifiantUtilisateur());

        depot.publierFiche(fiche);
        return numero;
    }

    public Page<VueFiche> bibliotheque(ContexteAutorisation contexte, Pagination pagination) {
        contexte.exigerPermission("education.fiches.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT);
        return depot.bibliotheque(contexte, pagination).transformer(GererLeContenuEducatif::versVue);
    }

    /** Remet la <strong>version courante</strong> d'une fiche à un usager suivi. */
    @Journalise(ActeJournalise.REMETTRE_FICHE_EDUCATIVE)
    public String remettre(ContexteAutorisation contexte, IdentifiantUsager usager, String codeFiche) {
        contexte.exigerPermission("education.fiches.remettre", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        UsagerInscrit inscrit = portee.exigerLEcriture(contexte, "education.fiches.remettre", usager);

        FicheEducative fiche = depot.ficheCourante(contexte, codeFiche)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.education.fiche-introuvable",
                        "Fiche introuvable : {{codeFiche}}",
                        ParametreDeRefus.texte("codeFiche", String.valueOf(codeFiche))));
        contexte.exigerMemeEtablissement(fiche.etablissement());

        RemiseFiche remise = RemiseFiche.remettre(inscrit.usager(), fiche, contexte.identifiantUtilisateur(),
                horloge.instant());
        depot.enregistrerRemise(remise);
        return remise.identifiant().toString();
    }

    /** Fiches remises à un usager — lisibles par lui, par son équipe et par un tiers consenti. */
    public List<VueRemise> mesFiches(ContexteAutorisation contexte, IdentifiantUsager usager) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);

        return depot.remisesDe(contexte, usager).stream()
                .map(remise -> versVueRemise(contexte, remise))
                .toList();
    }

    public void marquerLue(ContexteAutorisation contexte, String identifiantRemise) {
        RemiseFiche remise = depot.remise(contexte, UUID.fromString(identifiantRemise))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.education.remise-introuvable",
                        "Remise introuvable."));

        portee.exigerLAcces(contexte, remise.usager(), AccesAuDossier.Action.CONSULTER);

        depot.enregistrerRemise(remise.marquerLue(horloge.instant()));
    }

    private VueRemise versVueRemise(ContexteAutorisation contexte, RemiseFiche remise) {
        // La fiche est relue dans la version *remise*, non dans la version courante : c'est tout
        // l'intérêt d'avoir consigné le numéro de version au moment de la remise.
        FicheEducative fiche = depot.fiche(contexte, remise.codeFiche(), remise.numeroVersion())
                .orElse(null);
        return new VueRemise(remise.identifiant().toString(), remise.codeFiche(),
                remise.numeroVersion(),
                fiche == null ? remise.codeFiche() : fiche.titre(),
                fiche == null ? null : fiche.resume(),
                // Une version retirée de la bibliothèque laisse la remise au dossier : le dire
                // vaut mieux qu'un écran vide dont l'usager croirait qu'il n'a pas chargé.
                fiche == null
                        ? "Le texte de cette fiche n'est plus disponible dans la version qui vous "
                                + "a été remise. Votre équipe peut vous le redonner."
                        : fiche.contenu(),
                remise.remiseA(), remise.lueA());
    }

    private static VueFiche versVue(FicheEducative fiche) {
        return new VueFiche(fiche.code(), fiche.numeroVersion(), fiche.titre(), fiche.resume(),
                fiche.contenu(), fiche.langue(), fiche.publieeA(), fiche.publieePar());
    }
}
