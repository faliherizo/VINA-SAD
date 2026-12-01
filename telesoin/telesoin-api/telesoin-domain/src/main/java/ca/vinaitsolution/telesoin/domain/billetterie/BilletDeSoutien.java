package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Une demande de soutien, numérotée et suivie jusqu'à sa fermeture (Devis 14.1, 14.2; Contrat 10.19; ADR-0105).
 *
 * <p>Elle vient d'une personne de l'établissement, ou de la supervision quand une alerte P1 ou P2 se déclenche — elle
 * n'a alors pas d'établissement : l'incident est celui de la plateforme. Son état, sa priorité et ses instants de
 * prise en charge et de résolution se <strong>déduisent de l'historique</strong>, qui ne fait que s'allonger : chaque
 * geste rend une nouvelle demande, dont le dernier fait est à ajouter au dépôt. Une suite de faits impossible
 * (résoudre une demande qu'aucun technicien n'a prise en charge, commenter une demande fermée) est refusée, à la
 * construction comme au geste.
 */
public final class BilletDeSoutien {

    /** Auteur des faits que la supervision provoque, sans personne à leur origine. */
    public static final String SUPERVISION = "supervision";

    private final UUID identifiant;
    private final NumeroDeReference numero;
    private final Optional<IdentifiantEtablissement> etablissement;
    private final String demandeur;
    private final SaisieDeLaDemande saisie;
    private final Optional<OccurrenceDIncident> incident;
    private final List<EvenementDuBillet> evenements;
    private final EtatDuBillet etat;

    /** Ce que le dépôt relit; l'historique est rejoué pour en vérifier la suite. */
    public BilletDeSoutien(Ouverture ouverture, Optional<IdentifiantEtablissement> etablissement,
                           SaisieDeLaDemande saisie, Optional<OccurrenceDIncident> incident,
                           List<EvenementDuBillet> evenements) {
        if (ouverture == null || etablissement == null || saisie == null || incident == null || evenements == null
                || evenements.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.demande-soutien-porte-ouverture-saisie-historique",
                    "Une demande de soutien porte son ouverture, sa saisie et son historique.");
        }
        if (etablissement.isEmpty() && incident.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.demande-sans-etablissement-peut-venir-supervision",
                    "Une demande sans établissement ne peut venir que de la supervision.");
        }
        this.identifiant = ouverture.billet();
        this.numero = ouverture.numero();
        this.etablissement = etablissement;
        this.demandeur = evenements.getFirst().auteur();
        this.saisie = saisie;
        this.incident = incident;
        this.evenements = List.copyOf(evenements);
        this.etat = rejouer(this.evenements);
    }

    /** Une personne de l'établissement ouvre une demande; elle reçoit son numéro de référence. */
    public static BilletDeSoutien ouvrir(Ouverture ouverture, IdentifiantEtablissement etablissement,
                                         SaisieDeLaDemande saisie) {
        return new BilletDeSoutien(ouverture, Optional.ofNullable(etablissement), saisie, Optional.empty(),
                List.of(premier(ouverture)));
    }

    /**
     * La supervision ouvre une demande pour une alerte P1 ou P2 de la plateforme : catégorie « incident », qualifiée
     * d'emblée au niveau que porte la règle d'alerte.
     */
    public static BilletDeSoutien ouvrirPourUnIncident(Ouverture ouverture, OccurrenceDIncident occurrence,
                                                       PrioriteDeSoutien priorite, UUID faitDeQualification) {
        if (occurrence == null || priorite == null || faitDeQualification == null) {
            throw new RegleMetierViolee("refus.domaine.billetterie.demande-ouverte-supervision-porte-incident-priorite",
                    "Une demande ouverte par la supervision porte son incident et sa priorité.");
        }
        SaisieDeLaDemande saisie = new SaisieDeLaDemande(CategorieDeDemande.INCIDENT, "Alerte " + occurrence.alerte(),
                occurrence.resume().isEmpty() ? "Alerte de la supervision : " + occurrence.alerte() : occurrence.resume(),
                priorite);
        Geste geste = ouverture.geste();
        EvenementDuBillet qualification = new EvenementDuBillet(faitDeQualification, NatureDeLEvenement.QUALIFICATION,
                geste.par(), geste.a(), "", false, Optional.of(priorite));
        return new BilletDeSoutien(ouverture, Optional.empty(), saisie, Optional.of(occurrence),
                List.of(premier(ouverture), qualification));
    }

    private static EvenementDuBillet premier(Ouverture ouverture) {
        Geste geste = ouverture.geste();
        return EvenementDuBillet.simple(geste.fait(), NatureDeLEvenement.OUVERTURE, geste.par(), geste.a());
    }

    /** Le soutien attribue (ou corrige) le niveau de priorité (Contrat 10.19.01). */
    public BilletDeSoutien qualifier(Geste geste, PrioriteDeSoutien priorite) {
        if (priorite == null) {
            throw new RegleMetierViolee("refus.domaine.billetterie.qualification-attribue-niveau-priorite",
                    "Une qualification attribue un niveau de priorité.");
        }
        return avec(new EvenementDuBillet(geste.fait(), NatureDeLEvenement.QUALIFICATION, geste.par(), geste.a(), "",
                false, Optional.of(priorite)));
    }

    /** Un technicien prend la demande : le « retour d'appel » qui arrête le délai de réponse (Contrat 10.19.04). */
    public BilletDeSoutien prendreEnCharge(Geste geste) {
        return avec(EvenementDuBillet.simple(geste.fait(), NatureDeLEvenement.PRISE_EN_CHARGE, geste.par(), geste.a()));
    }

    /** Un commentaire, public ou — pour le soutien seulement — interne. */
    public BilletDeSoutien commenter(Geste geste, String texte, boolean interne) {
        return avec(new EvenementDuBillet(geste.fait(), NatureDeLEvenement.COMMENTAIRE, geste.par(), geste.a(), texte,
                interne, Optional.empty()));
    }

    /** La correction ou le contournement appliqué, qui arrête le délai de résolution (Contrat 10.19.05). */
    public BilletDeSoutien resoudre(Geste geste, String solution) {
        return avec(EvenementDuBillet.ecrit(geste.fait(), NatureDeLEvenement.RESOLUTION, geste.par(), geste.a(),
                solution));
    }

    public BilletDeSoutien fermer(Geste geste) {
        return avec(EvenementDuBillet.simple(geste.fait(), NatureDeLEvenement.FERMETURE, geste.par(), geste.a()));
    }

    /**
     * Le demandeur rouvre une demande résolue qui ne l'est pas vraiment. Sans délai de réouverture fixé, il le peut
     * tant qu'elle n'est pas fermée; avec un délai, jusqu'à ce délai après la résolution, même fermée.
     */
    public BilletDeSoutien rouvrir(Geste geste, String motif, Optional<Duration> delaiDeReouverture) {
        if (etat == EtatDuBillet.FERME && delaiDeReouverture.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.demande-fermee-rouvre-ouvrez-autre",
                    "Une demande fermée ne se rouvre pas : ouvrez-en une autre.");
        }
        Instant limite = delaiDeReouverture.flatMap(delai -> resoluA().map(resolu -> resolu.plus(delai)))
                .orElse(Instant.MAX);
        if (geste.a().isAfter(limite)) {
            throw new RegleMetierViolee("refus.domaine.billetterie.delai-reouverture-ecoule-ouvrez-autre-demande",
                    "Le délai de réouverture est écoulé : ouvrez une autre demande.");
        }
        return avec(EvenementDuBillet.ecrit(geste.fait(), NatureDeLEvenement.REOUVERTURE, geste.par(), geste.a(),
                motif));
    }

    /** Une nouvelle occurrence de l'alerte d'origine, survenue pendant que la demande est encore ouverte. */
    public BilletDeSoutien rattacher(Geste geste, OccurrenceDIncident occurrence) {
        return avec(EvenementDuBillet.ecrit(geste.fait(), NatureDeLEvenement.RATTACHEMENT_D_INCIDENT, geste.par(),
                geste.a(), "Nouvelle occurrence de l'alerte « %s », commencée le %s."
                        .formatted(occurrence.alerte(), occurrence.debutA())));
    }

    /** La supervision annonce que l'alerte d'origine est rétablie; la demande reste au soutien, qui la résout. */
    public BilletDeSoutien noterLeRetablissement(Geste geste) {
        return avec(EvenementDuBillet.ecrit(geste.fait(), NatureDeLEvenement.RETABLISSEMENT_D_INCIDENT, geste.par(),
                geste.a(), "La supervision annonce l'alerte rétablie."));
    }

    private BilletDeSoutien avec(EvenementDuBillet evenement) {
        List<EvenementDuBillet> suite = new ArrayList<>(evenements);
        suite.add(evenement);
        EvenementDuBillet ouverture = evenements.getFirst();
        return new BilletDeSoutien(new Ouverture(identifiant, numero, new Geste(ouverture.identifiant(),
                ouverture.auteur(), ouverture.survenuA())), etablissement, saisie, incident, suite);
    }

    private static EtatDuBillet rejouer(List<EvenementDuBillet> evenements) {
        if (evenements.getFirst().nature() != NatureDeLEvenement.OUVERTURE) {
            throw new RegleMetierViolee("refus.domaine.billetterie.historique-demande-commence-ouverture",
                    "L'historique d'une demande commence par son ouverture.");
        }
        EtatDuBillet etat = EtatDuBillet.OUVERT;
        for (EvenementDuBillet evenement : evenements.subList(1, evenements.size())) {
            etat = etat.apres(evenement.nature());
        }
        return etat;
    }

    public UUID identifiant() {
        return identifiant;
    }

    public NumeroDeReference numero() {
        return numero;
    }

    public Optional<IdentifiantEtablissement> etablissement() {
        return etablissement;
    }

    public String demandeur() {
        return demandeur;
    }

    public SaisieDeLaDemande saisie() {
        return saisie;
    }

    public Optional<OccurrenceDIncident> incident() {
        return incident;
    }

    public List<EvenementDuBillet> evenements() {
        return evenements;
    }

    /** Ce que le demandeur lit : tout, sauf les notes internes du soutien. */
    public List<EvenementDuBillet> evenementsPublics() {
        return evenements.stream().filter(evenement -> !evenement.interne()).toList();
    }

    /** Le dernier fait, celui qu'un geste vient d'ajouter. */
    public EvenementDuBillet dernier() {
        return evenements.getLast();
    }

    public EtatDuBillet etat() {
        return etat;
    }

    public Instant ouvertA() {
        return evenements.getFirst().survenuA();
    }

    /** Le niveau attribué par la dernière qualification; vide tant que le soutien n'a pas qualifié. */
    public Optional<PrioriteDeSoutien> priorite() {
        return derniere(NatureDeLEvenement.QUALIFICATION).flatMap(EvenementDuBillet::priorite);
    }

    /** La première prise en charge : c'est elle que mesure le délai de réponse. */
    public Optional<Instant> prisEnChargeA() {
        return evenements.stream().filter(evenement -> evenement.nature() == NatureDeLEvenement.PRISE_EN_CHARGE)
                .map(EvenementDuBillet::survenuA).findFirst();
    }

    /** La résolution en vigueur : vide si la demande n'est pas résolue, ou a été rouverte depuis. */
    public Optional<Instant> resoluA() {
        if (etat != EtatDuBillet.RESOLU && etat != EtatDuBillet.FERME) {
            return Optional.empty();
        }
        return derniere(NatureDeLEvenement.RESOLUTION).map(EvenementDuBillet::survenuA);
    }

    /** Le dernier rétablissement de l'alerte d'origine annoncé par la supervision. */
    public Optional<Instant> incidentRetabliA() {
        return derniere(NatureDeLEvenement.RETABLISSEMENT_D_INCIDENT).map(EvenementDuBillet::survenuA);
    }

    private Optional<EvenementDuBillet> derniere(NatureDeLEvenement nature) {
        return evenements.reversed().stream().filter(evenement -> evenement.nature() == nature).findFirst();
    }
}
