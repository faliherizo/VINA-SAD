package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.sante.ResumeSante;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

/**
 * Fenêtre de dossier soumise à l'aide à l'interprétation : mesures d'objets connectés, réponses aux
 * questionnaires, alertes et adhésion, sur une période bornée.
 *
 * <p><strong>Ce que ce modèle ne porte pas est aussi important que ce qu'il porte.</strong> Aucun
 * nom, aucun numéro d'assurance maladie, aucune date de naissance, aucune adresse : seulement l'âge
 * en années et le sexe, qui changent l'interprétation d'une fréquence cardiaque ou d'une tension.
 * L'identifiant de l'usager reste ici pour rattacher la synthèse au dossier, mais
 * {@link #exposeSansIdentifiantDirect()} — la seule forme transmise à un rédacteur externe — ne le
 * contient pas.
 *
 * <p>Le rendu textuel appartient au domaine, non à l'adaptateur, et c'est délibéré : <em>ce qui est
 * divulgué à un tiers est une règle métier</em>. Le laisser à l'infrastructure ferait dépendre la
 * minimisation des renseignements de santé du soin apporté à une classe technique, et un ajout
 * distrait de champ suffirait à faire sortir un nom du périmètre. Ici, un test du domaine le
 * constate.
 */
public record DonneesAInterpreter(
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        String codeProtocole,
        Instant debut,
        Instant fin,
        String motifDeLaDemande,
        ProfilSommaire profil,
        List<PointObserve> mesures,
        List<ReponseObservee> reponses,
        List<AlerteObservee> alertes,
        AdherenceObservee adherence,
        ResumeSante contexteDeSante) {

    public DonneesAInterpreter {
        Objects.requireNonNull(usager, "L'usager est obligatoire.");
        Objects.requireNonNull(etablissement, "L'établissement est obligatoire.");
        if (debut == null || fin == null || fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.interpretation.fenetre-lue-doit-etre-bornee-orientee-synthese",
                    "La fenêtre lue doit être bornée et orientée : une synthèse sans période est "
                            + "impossible à recouper avec le dossier.");
        }
        mesures = mesures == null ? List.of() : List.copyOf(mesures);
        reponses = reponses == null ? List.of() : List.copyOf(reponses);
        alertes = alertes == null ? List.of() : List.copyOf(alertes);
        motifDeLaDemande = motifDeLaDemande == null || motifDeLaDemande.isBlank()
                ? null : motifDeLaDemande.strip();
        contexteDeSante = contexteDeSante == null ? ResumeSante.vide() : contexteDeSante;
    }

    /** Âge et sexe : le strict nécessaire pour que les valeurs physiologiques s'interprètent. */
    public record ProfilSommaire(int ageAnnees, String sexe) {

        public ProfilSommaire {
            if (ageAnnees < 0 || ageAnnees > 130) {
                throw new RegleMetierViolee("refus.domaine.interpretation.age-hors-toute-plage-plausible",
                        "Âge hors de toute plage plausible.");
            }
            sexe = sexe == null || sexe.isBlank() ? "non précisé" : sexe.strip();
        }
    }

    public record PointObserve(String parametre, BigDecimal valeur, String unite, Instant priseA,
                               String seuilApplicable, boolean horsSeuil) {
    }

    public record ReponseObservee(String codeQuestionnaire, String titre, Instant repondueA,
                                  List<LigneDeReponse> lignes) {

        public ReponseObservee {
            lignes = lignes == null ? List.of() : List.copyOf(lignes);
        }
    }

    public record LigneDeReponse(String question, String reponse) {
    }

    public record AlerteObservee(String niveau, String motif, Instant genereeA, String etat) {
    }

    public record AdherenceObservee(int attendues, int satisfaites, int nonPrises,
                                    int prisesNonTransmises) {
    }

    /**
     * Y a-t-il matière à interpréter ?
     *
     * <p>Un dossier vide ne produit pas une synthèse vide : il produit une synthèse inventée. C'est
     * le mode de défaillance propre aux modèles de langage — sollicités sans matière, ils écrivent
     * quand même. Le refus est donc en amont de l'appel, jamais après.
     */
    public boolean estInterpretable() {
        return !mesures.isEmpty() || !reponses.isEmpty() || !alertes.isEmpty();
    }

    public int nombreDeSources() {
        return mesures.size() + reponses.size() + alertes.size();
    }

    public long dureeEnJours() {
        return ChronoUnit.DAYS.between(debut, fin);
    }

    /**
     * Rendu textuel transmis au rédacteur, <strong>dépourvu de tout identifiant direct</strong>.
     *
     * <p>Déterministe : deux appels sur les mêmes données produisent le même texte, ce qui rend la
     * mise en cache du préfixe possible et les essais reproductibles.
     */
    public String exposeSansIdentifiantDirect() {
        StringJoiner texte = new StringJoiner("\n");
        texte.add("Personne suivie : %d ans, sexe %s.".formatted(profilOuDefaut().ageAnnees(),
                profilOuDefaut().sexe()));
        texte.add("Protocole de télésuivi appliqué : %s."
                .formatted(codeProtocole == null || codeProtocole.isBlank() ? "non précisé" : codeProtocole));
        texte.add("Fenêtre lue : du %s au %s (%d jours).".formatted(debut, fin, dureeEnJours()));
        if (motifDeLaDemande != null) {
            // Ce que la personne soignante cherche oriente la lecture bien plus que n'importe
            // quelle consigne générale : « elle tousse depuis trois jours » ne se lit pas comme
            // « bilan mensuel de routine ».
            texte.add("Motif de la demande : %s".formatted(motifDeLaDemande));
        }

        /*
         * Le dossier de santé vient en premier, et ce n'est pas un détail de mise en page.
         *
         * Une saturation à 88 % ne se lit pas de la même façon chez une personne suivie pour une
         * MPOC sévère et chez une personne en convalescence. Présenter les valeurs avant le
         * contexte reviendrait à demander de juger d'abord, de comprendre ensuite.
         */
        texte.add("");
        texte.add("DOSSIER DE SANTÉ CONNU");
        texte.add("  Problèmes de santé actifs : %s".formatted(
                contexteDeSante.problemesActifs().isEmpty() ? "aucun consigné"
                        : String.join(" ; ", contexteDeSante.problemesActifs())));
        texte.add("  Allergies et intolérances : %s".formatted(
                contexteDeSante.allergies().isEmpty()
                        ? contexteDeSante.statutAllergique()
                        : String.join(" ; ", contexteDeSante.allergies())));
        texte.add("  Médication active : %s".formatted(
                contexteDeSante.medicationActive().isEmpty() ? "aucune consignée"
                        : String.join(" ; ", contexteDeSante.medicationActive())));

        texte.add("");
        texte.add("MESURES TRANSMISES PAR LES OBJETS CONNECTÉS ET LES SAISIES (%d)".formatted(mesures.size()));
        if (mesures.isEmpty()) {
            texte.add("  aucune sur la période.");
        }
        for (PointObserve point : mesures) {
            texte.add("  %s | %s %s | %s%s%s".formatted(
                    point.priseA(), point.valeur(), point.unite(), point.parametre(),
                    point.seuilApplicable() == null ? "" : " | seuil : " + point.seuilApplicable(),
                    point.horsSeuil() ? " | HORS SEUIL" : ""));
        }

        texte.add("");
        texte.add("RÉPONSES AUX QUESTIONNAIRES (%d)".formatted(reponses.size()));
        if (reponses.isEmpty()) {
            texte.add("  aucune sur la période.");
        }
        for (ReponseObservee reponse : reponses) {
            texte.add("  %s — « %s » (%s)".formatted(reponse.repondueA(), reponse.titre(),
                    reponse.codeQuestionnaire()));
            for (LigneDeReponse ligne : reponse.lignes()) {
                texte.add("      %s : %s".formatted(ligne.question(), ligne.reponse()));
            }
        }

        texte.add("");
        texte.add("ALERTES PRODUITES PAR LES SEUILS DU PROTOCOLE (%d)".formatted(alertes.size()));
        if (alertes.isEmpty()) {
            texte.add("  aucune sur la période.");
        }
        for (AlerteObservee alerte : alertes) {
            texte.add("  %s | %s | %s | état : %s".formatted(alerte.genereeA(), alerte.niveau(),
                    alerte.motif(), alerte.etat()));
        }

        if (adherence != null) {
            texte.add("");
            texte.add(("ADHÉSION : %d occurrences échues, %d satisfaites, %d jamais prises, "
                    + "%d prises mais transmises hors fenêtre.").formatted(
                    adherence.attendues(), adherence.satisfaites(), adherence.nonPrises(),
                    adherence.prisesNonTransmises()));
        }
        return texte.toString();
    }

    private ProfilSommaire profilOuDefaut() {
        return profil == null ? new ProfilSommaire(0, null) : profil;
    }
}
