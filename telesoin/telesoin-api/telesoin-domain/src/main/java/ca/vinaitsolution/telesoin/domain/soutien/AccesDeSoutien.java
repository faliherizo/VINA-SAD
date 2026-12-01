package ca.vinaitsolution.telesoin.domain.soutien;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Accès de soutien encadré (Devis 16.7, ADR-0037) : le soutien de la plateforme demande, l'établissement
 * autorise, l'accès s'éteint de lui-même à l'échéance, et chaque usage est vérifié puis rattaché.
 *
 * <p><strong>Refus par défaut</strong> : une demande n'ouvre rien; seule l'approbation d'une autre
 * personne que le demandeur, de l'établissement visé, ouvre l'accès, pour la durée accordée — jamais
 * plus que demandé, jamais plus que le plafond de l'établissement. L'établissement peut le révoquer à
 * tout moment. L'expiration n'est le geste de personne : la situation se calcule à l'instant de la
 * question, si bien qu'un accès échu est refusé à la requête qui suit son échéance.
 *
 * <p>L'objet est immuable : chaque décision en produit un nouveau, que le dépôt ajoute.
 */
public final class AccesDeSoutien {

    private final UUID identifiant;
    private final IdentifiantEtablissement etablissement;
    private final String demandeur;
    private final DemandeDeSoutien demande;
    private final Instant demandeLe;
    private final List<DecisionSurLAcces> decisions;

    public AccesDeSoutien(UUID identifiant, IdentifiantEtablissement etablissement, String demandeur,
                          DemandeDeSoutien demande, Instant demandeLe, List<DecisionSurLAcces> decisions) {
        if (identifiant == null || etablissement == null || demandeur == null || demandeur.isBlank()
                || demande == null || demandeLe == null || decisions == null) {
            throw new RegleMetierViolee("refus.domaine.soutien.acces-soutien-porte-etablissement-demandeur-demande",
                    "Un accès de soutien porte son établissement, son demandeur et sa demande.");
        }
        exigerUneSuiteValide(decisions);
        this.identifiant = identifiant;
        this.etablissement = etablissement;
        this.demandeur = demandeur;
        this.demande = demande;
        this.demandeLe = demandeLe;
        this.decisions = List.copyOf(decisions);
    }

    /**
     * Le soutien demande un accès. La durée ne dépasse pas le plafond que l'établissement visé a fixé :
     * c'est lui qui dit jusqu'où il veut bien qu'on lui demande.
     */
    public static AccesDeSoutien demander(UUID identifiant, IdentifiantEtablissement etablissement,
                                          String demandeur, DemandeDeSoutien demande, int plafondEnHeures,
                                          Instant maintenant) {
        if (demande != null && demande.heures() > plafondEnHeures) {
            throw new RegleMetierViolee("refus.domaine.soutien.duree-demandee-h-depasse-plafond-fixe-etablissement",
                    "La durée demandée ({{demande}} h) dépasse le plafond fixé par l'établissement ({{plafondEnHeures}} h).",
                    ParametreDeRefus.texte("demande", String.valueOf(demande.heures())),
                    ParametreDeRefus.texte("plafondEnHeures", String.valueOf(plafondEnHeures)));
        }
        return new AccesDeSoutien(identifiant, etablissement, demandeur, demande, maintenant, List.of());
    }

    /**
     * L'établissement approuve, pour la durée demandée ou pour moins.
     *
     * @param heuresAccordees {@code null} : la durée demandée
     */
    public AccesDeSoutien approuver(String par, Integer heuresAccordees, Instant maintenant) {
        exigerEnAttente(maintenant);
        exigerUneAutrePersonne(par);
        int heures = heuresAccordees == null ? demande.heures() : heuresAccordees;
        if (heures < 1 || heures > demande.heures()) {
            throw new RegleMetierViolee("refus.domaine.soutien.etablissement-accorde-1-h-duree-demandee",
                    "L'établissement accorde de 1 à {{demande}} h, la durée demandée.",
                    ParametreDeRefus.texte("demande", String.valueOf(demande.heures())));
        }
        return avec(new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, par, null, maintenant,
                Optional.of(maintenant.plus(Duration.ofHours(heures)))));
    }

    public AccesDeSoutien refuser(String par, String motif, Instant maintenant) {
        exigerEnAttente(maintenant);
        exigerUneAutrePersonne(par);
        return avec(new DecisionSurLAcces(NatureDeLaDecision.REFUS, par, motif, maintenant, Optional.empty()));
    }

    /** L'établissement retire un accès en cours; il prend fin à cet instant. */
    public AccesDeSoutien revoquer(String par, String motif, Instant maintenant) {
        if (situationLe(maintenant) != SituationDeLAcces.EN_COURS) {
            throw new RegleMetierViolee("refus.domaine.soutien.seul-acces-cours-revoque",
                    "Seul un accès en cours se révoque.");
        }
        return avec(new DecisionSurLAcces(NatureDeLaDecision.REVOCATION, par, motif, maintenant, Optional.empty()));
    }

    /**
     * Vérifie, à chaque usage, que l'accès est en cours, que celui qui l'invoque est le demandeur et que
     * la lecture relève de sa portée; rend alors l'acte à rattacher à l'accès.
     */
    public ActeDuSoutien utiliser(UUID identifiantDeLActe, String utilisateur, PorteeDuSoutien portee,
                                  Instant maintenant) {
        SituationDeLAcces situation = situationLe(maintenant);
        if (situation != SituationDeLAcces.EN_COURS) {
            throw new AccesRefuse("refus.domaine.soutien.acces-soutien-cours",
                    "L'accès de soutien n'est pas en cours : {{situation}}.",
                    ParametreDeRefus.texte("situation", String.valueOf(situation.enClair())));
        }
        if (!demandeur.equals(utilisateur)) {
            throw new AccesRefuse("refus.domaine.soutien.acces-soutien-sert-personne-qui-demande",
                    "Un accès de soutien ne sert qu'à la personne qui l'a demandé.");
        }
        if (!demande.portees().contains(portee)) {
            throw new AccesRefuse("refus.domaine.soutien.acces-soutien-couvre",
                    "Cet accès de soutien ne couvre pas : {{portee}}.",
                    ParametreDeRefus.texte("portee", String.valueOf(portee.libelle())));
        }
        return new ActeDuSoutien(identifiantDeLActe, identifiant, etablissement, portee, utilisateur, maintenant);
    }

    public SituationDeLAcces situationLe(Instant instant) {
        if (decisions.isEmpty()) {
            return SituationDeLAcces.EN_ATTENTE;
        }
        if (decisions.getFirst().nature() == NatureDeLaDecision.REFUS) {
            return SituationDeLAcces.REFUSE;
        }
        if (revocation().filter(revoquee -> !instant.isBefore(revoquee.le())).isPresent()) {
            return SituationDeLAcces.REVOQUE;
        }
        return instant.isBefore(finAccordee()) ? SituationDeLAcces.EN_COURS : SituationDeLAcces.EXPIRE;
    }

    /** Ouverture de l'accès : l'instant de son approbation. */
    public Optional<Instant> debut() {
        return approbation().map(DecisionSurLAcces::le);
    }

    /** Fin effective : la révocation si elle a eu lieu, sinon l'échéance accordée. */
    public Optional<Instant> fin() {
        if (approbation().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(revocation().map(DecisionSurLAcces::le).orElse(finAccordee()));
    }

    /** La fin, lue au calendrier de l'établissement : c'est l'heure que ses gens verront à leur montre. */
    public Optional<LocalDateTime> echeanceAuCalendrier(ZoneId fuseauDeLEtablissement) {
        return fin().map(instant -> LocalDateTime.ofInstant(instant, fuseauDeLEtablissement));
    }

    /** La décision la plus récente, s'il y en a une. */
    public Optional<DecisionSurLAcces> derniereDecision() {
        return decisions.isEmpty() ? Optional.empty() : Optional.of(decisions.getLast());
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String demandeur() {
        return demandeur;
    }

    public DemandeDeSoutien demande() {
        return demande;
    }

    public Instant demandeLe() {
        return demandeLe;
    }

    public List<DecisionSurLAcces> decisions() {
        return decisions;
    }

    private Optional<DecisionSurLAcces> approbation() {
        return decisions.stream().filter(decision -> decision.nature() == NatureDeLaDecision.APPROBATION).findFirst();
    }

    private Optional<DecisionSurLAcces> revocation() {
        return decisions.stream().filter(decision -> decision.nature() == NatureDeLaDecision.REVOCATION).findFirst();
    }

    private Instant finAccordee() {
        return decisions.getFirst().finAccordee().orElseThrow();
    }

    private void exigerEnAttente(Instant maintenant) {
        if (situationLe(maintenant) != SituationDeLAcces.EN_ATTENTE) {
            throw new RegleMetierViolee("refus.domaine.soutien.demande-acces-soutien-deja-decidee",
                    "Cette demande d'accès de soutien est déjà décidée.");
        }
    }

    private void exigerUneAutrePersonne(String par) {
        if (demandeur.equals(par)) {
            throw new AccesRefuse("refus.domaine.soutien.demandeur-autorise-propre-acces-soutien",
                    "Le demandeur n'autorise pas son propre accès de soutien.");
        }
    }

    private AccesDeSoutien avec(DecisionSurLAcces decision) {
        List<DecisionSurLAcces> suite = new ArrayList<>(decisions);
        suite.add(decision);
        return new AccesDeSoutien(identifiant, etablissement, demandeur, demande, demandeLe, suite);
    }

    /* Approbation ou refus d'abord; une révocation ne suit qu'une approbation; rien après. */
    private static void exigerUneSuiteValide(List<DecisionSurLAcces> decisions) {
        boolean valide = switch (decisions.size()) {
            case 0 -> true;
            case 1 -> decisions.getFirst().nature() != NatureDeLaDecision.REVOCATION;
            case 2 -> decisions.get(0).nature() == NatureDeLaDecision.APPROBATION
                    && decisions.get(1).nature() == NatureDeLaDecision.REVOCATION;
            default -> false;
        };
        if (!valide) {
            throw new RegleMetierViolee("refus.domaine.soutien.acces-decide-fois-puis-revoque-plus-fois",
                    "Un accès se décide une fois, puis se révoque au plus une fois s'il est approuvé.");
        }
    }
}
