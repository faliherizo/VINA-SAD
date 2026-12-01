package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Le service rendu d'une occurrence d'intervention planifiée (critères 7.1 à 7.6 du Devis, ADR-0043) : un
 * seul par occurrence, confirmé une fois, puis corrigé par ajout de versions.
 *
 * <p>La première version vaut dès sa confirmation. Une correction ne vaut qu'une fois approuvée, par une
 * autre personne que son auteur; refusée, elle reste au dossier, avec le motif du refus. Une seule
 * correction attend à la fois : la suivante se propose sur ce qui vaut, une fois la précédente tranchée.
 */
public final class ServiceRendu {

    /** Ce que le service rendu cite de la planification, figé à la confirmation. */
    public record Entete(UUID identifiant, IdentifiantEtablissement etablissement, UUID occurrence,
                         UUID intervention, IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager) {

        public Entete {
            if (identifiant == null || etablissement == null || occurrence == null || intervention == null
                    || equipe == null) {
                throw new RegleMetierViolee("refus.domaine.servicerendu.service-rendu-appartient-occurrence-planifiee",
                        "Un service rendu appartient à une occurrence planifiée, à son équipe et à "
                        + "son établissement.");
            }
            usager = usager == null ? Optional.empty() : usager;
        }
    }

    /** Où en est une version. */
    public enum Situation {
        /** Celle qui vaut. */
        EN_VIGUEUR,
        /** Elle a valu, une correction approuvée l'a remplacée. */
        REMPLACEE,
        /** Une correction qui attend son approbation. */
        EN_ATTENTE,
        /** Une correction refusée : elle n'a jamais valu. */
        REFUSEE
    }

    private final Entete entete;
    private final List<VersionDuServiceRendu> versions;
    private final List<DecisionSurCorrection> decisions;

    private ServiceRendu(Entete entete, List<VersionDuServiceRendu> versions, List<DecisionSurCorrection> decisions) {
        this.entete = entete;
        this.versions = new ArrayList<>(versions);
        this.versions.sort(Comparator.comparingInt(VersionDuServiceRendu::numero));
        this.decisions = new ArrayList<>(decisions);
    }

    /** La confirmation : la première version, qui vaut tout de suite. */
    public static ServiceRendu confirmer(Entete entete, VersionDuServiceRendu confirmation) {
        if (entete == null || confirmation == null || confirmation.numero() != 1) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-rendu-nait-sa-confirmation-sa-premiere",
                    "Un service rendu naît de sa confirmation, sa première version.");
        }
        return new ServiceRendu(entete, List.of(confirmation), List.of());
    }

    /** Le service rendu relu de la persistance. */
    public static ServiceRendu reconstituer(Entete entete, List<VersionDuServiceRendu> versions,
                                            List<DecisionSurCorrection> decisions) {
        if (entete == null || versions == null || versions.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-rendu-relu-moins-sa-confirmation",
                    "Un service rendu relu a au moins sa confirmation.");
        }
        return new ServiceRendu(entete, versions, decisions == null ? List.of() : decisions);
    }

    /**
     * Propose une correction : une nouvelle version, qui attend son approbation. Elle doit changer quelque
     * chose à ce qui vaut, et aucune autre correction ne doit être en attente.
     */
    public VersionDuServiceRendu proposer(UUID identifiant, ConstatDuService constat, Signature signature,
                                          String motif) {
        if (correctionEnAttente().isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.correction-attend-deja-son-approbation-faites",
                    "Une correction attend déjà son approbation : faites-la trancher d'abord.");
        }
        if (enVigueur().constat().equals(constat)) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.correction-change-rien-service-rendu",
                    "Cette correction ne change rien au service rendu.");
        }
        VersionDuServiceRendu correction = new VersionDuServiceRendu(identifiant, derniere().numero() + 1, constat,
                signature, Optional.ofNullable(motif));
        versions.add(correction);
        return correction;
    }

    /** Approuve ou refuse la correction en attente; jamais par son auteur. */
    public DecisionSurCorrection decider(UUID identifiant, int numero, boolean approuver, String par, Instant le,
                                         String motif) {
        VersionDuServiceRendu attendue = correctionEnAttente()
                .filter(version -> version.numero() == numero)
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.servicerendu.version-attend-aucune-approbation",
                        "La version {{numero}} n'attend aucune approbation.",
                        ParametreDeRefus.texte("numero", String.valueOf(numero))));
        if (attendue.signature().auteur().equals(par)) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.approuve-sa-propre-correction-autre-personne",
                    "On n'approuve pas sa propre correction : une autre personne en décide.");
        }
        DecisionSurCorrection decision = new DecisionSurCorrection(identifiant, attendue.identifiant(), approuver, par,
                le, Optional.ofNullable(motif));
        decisions.add(decision);
        return decision;
    }

    /** La version qui vaut : la dernière approuvée, ou la confirmation. */
    public VersionDuServiceRendu enVigueur() {
        return versions.stream().filter(version -> !version.estUneCorrection() || decision(version)
                        .map(DecisionSurCorrection::approuvee).orElse(false))
                .max(Comparator.comparingInt(VersionDuServiceRendu::numero)).orElseThrow();
    }

    public Optional<VersionDuServiceRendu> correctionEnAttente() {
        return versions.stream().filter(VersionDuServiceRendu::estUneCorrection)
                .filter(version -> decision(version).isEmpty()).findFirst();
    }

    public Situation situation(VersionDuServiceRendu version) {
        if (version.equals(enVigueur())) {
            return Situation.EN_VIGUEUR;
        }
        Optional<DecisionSurCorrection> decision = decision(version);
        if (version.estUneCorrection() && decision.isEmpty()) {
            return Situation.EN_ATTENTE;
        }
        return decision.map(DecisionSurCorrection::approuvee).orElse(true) ? Situation.REMPLACEE : Situation.REFUSEE;
    }

    public Optional<DecisionSurCorrection> decision(VersionDuServiceRendu version) {
        return decisions.stream().filter(decision -> decision.version().equals(version.identifiant())).findFirst();
    }

    public Entete entete() {
        return entete;
    }

    public UUID identifiant() {
        return entete.identifiant();
    }

    public List<VersionDuServiceRendu> versions() {
        return List.copyOf(versions);
    }

    public List<DecisionSurCorrection> decisions() {
        return List.copyOf(decisions);
    }

    public VersionDuServiceRendu version(int numero) {
        return versions.stream().filter(version -> version.numero() == numero).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.servicerendu.service-rendu-version",
                        "Ce service rendu n'a pas de version {{numero}}.",
                        ParametreDeRefus.texte("numero", String.valueOf(numero))));
    }

    private VersionDuServiceRendu derniere() {
        return versions.get(versions.size() - 1);
    }
}
