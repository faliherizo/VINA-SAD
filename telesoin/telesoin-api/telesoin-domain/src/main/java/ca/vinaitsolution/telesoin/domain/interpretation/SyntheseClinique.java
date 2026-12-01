package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Synthèse d'aide à l'interprétation : lecture d'une fenêtre de dossier, produite par un rédacteur
 * identifié, destinée à être relue par une personne soignante.
 *
 * <p><strong>Ce n'est jamais un diagnostic, et le modèle l'empêche structurellement</strong> —
 * décision d'architecture AD-30 :
 *
 * <ul>
 *   <li>elle n'est <em>opposable</em> qu'après revue humaine ({@link #estOpposable()}) : tant qu'elle
 *       ne l'est pas, elle ne peut ni ouvrir une tâche, ni entrer dans un rapport, ni figurer dans
 *       une extraction ;</li>
 *   <li>elle cite toujours ses appuis, par la contrainte d'{@link Observation} ;</li>
 *   <li>chacune de ses pistes porte des éléments à vérifier, par la contrainte de
 *       {@link PisteClinique} ;</li>
 *   <li>elle est <em>signée</em> : le rédacteur — modèle et version, ou jeu de règles local — est
 *       affiché à l'écran, jamais effacé derrière « la plateforme » ;</li>
 *   <li>elle <em>se périme</em> : une lecture de mardi présentée le samedi comme l'état courant
 *       serait trompeuse, et c'est un défaut qu'aucune relecture ne rattrape.</li>
 * </ul>
 *
 * <p>Fait en écriture seule, comme les mesures : une synthèse n'est jamais réécrite. La revue
 * professionnelle produit une nouvelle instance ; refaire une lecture produit une nouvelle synthèse.
 */
public record SyntheseClinique(
        UUID identifiant,
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        Declencheur declencheur,
        Instant redigeeA,
        Instant fenetreDebut,
        Instant fenetreFin,
        int sourcesLues,
        NiveauDePreoccupation niveau,
        String resume,
        String resumePourLUsager,
        List<Observation> observations,
        List<PisteClinique> pistes,
        List<Recommandation> recommandations,
        String signature,
        RevueProfessionnelle revue) {

    /**
     * Durée au-delà de laquelle une synthèse cesse d'être présentée comme l'état courant.
     *
     * <p>Soixante-douze heures : au-delà, une pesée, une réponse de questionnaire ou une alerte a pu
     * survenir sans que la lecture en tienne compte. La synthèse demeure consultable — elle est un
     * fait daté du dossier — mais l'écran cesse de la donner pour actuelle.
     */
    public static final Duration DUREE_DE_PERTINENCE = Duration.ofHours(72);

    /** Un résumé plus long que cela n'est plus lu ; il est parcouru en diagonale, donc mal lu. */
    public static final int LONGUEUR_MAXIMALE_DU_RESUME = 1200;

    /**
     * Le résumé destiné à la personne suivie est plus court que celui destiné à l'équipe.
     *
     * <p>Ce n'est pas une contrainte technique : c'est qu'on ne lit pas de la même façon un dossier
     * qu'on ouvre par métier et un écran qu'on consulte chez soi, parfois debout, souvent sans
     * lunettes.
     */
    public static final int LONGUEUR_MAXIMALE_DU_RESUME_USAGER = 400;

    public SyntheseClinique {
        Objects.requireNonNull(identifiant, "L'identifiant de la synthèse est obligatoire.");
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-porte-toujours-usager-etablissement",
                    "Une synthèse porte toujours son usager et son établissement.");
        }
        if (declencheur == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-dit-qui-demandee",
                    "Une synthèse dit ce qui l'a demandée.");
        }
        if (redigeeA == null || fenetreDebut == null || fenetreFin == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-porte-heure-redaction-fenetre-lue",
                    "Une synthèse porte son heure de rédaction et la fenêtre lue.");
        }
        if (fenetreFin.isBefore(fenetreDebut)) {
            throw new RegleMetierViolee("refus.domaine.interpretation.fenetre-lue-doit-etre-orientee",
                    "La fenêtre lue doit être orientée.");
        }
        if (sourcesLues <= 0) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-produite-sans-aucune-donnee-lue-interprete",
                    "Une synthèse produite sans aucune donnée lue n'interprète rien : elle invente.");
        }
        if (niveau == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.degre-preoccupation-obligatoire",
                    "Le degré de préoccupation est obligatoire.");
        }
        if (resume == null || resume.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-tient-abord-resume-lisible",
                    "Une synthèse tient d'abord en un résumé lisible.");
        }
        if (resume.length() > LONGUEUR_MAXIMALE_DU_RESUME) {
            throw new RegleMetierViolee("refus.domaine.interpretation.resume-caracteres-dela-plus-lu-mais-parcouru",
                    "Résumé de {{resume}} caractères : au-delà de {{longueurMaximaleDuResume}}, il n'est plus lu mais parcouru.",
                    ParametreDeRefus.texte("resume", String.valueOf(resume.length())),
                    ParametreDeRefus.texte("longueurMaximaleDuResume", String.valueOf(LONGUEUR_MAXIMALE_DU_RESUME)));
        }
        /*
         * Une lecture qu'on ne sait pas expliquer à la personne concernée n'est pas finie.
         *
         * Le résumé destiné à l'équipe parle de seuils, de bornes et d'alertes de protocole — le
         * vocabulaire juste, entre soignants. Servi tel quel dans l'espace de l'usagère, il rend
         * inquiétant ce que personne n'est là pour expliquer, et contredit la règle même de cet
         * espace : ni alerte, ni seuil, ni courbe. Exiger les deux rédactions plutôt que d'en
         * dériver une par filtrage rend le défaut impossible, au lieu de le rendre discret.
         */
        if (resumePourLUsager == null || resumePourLUsager.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.lecture-doit-etre-dite-mots-personne-concernee",
                    "Une lecture doit être dite dans les mots de la personne concernée, non "
                            + "seulement dans ceux de l'équipe.");
        }
        if (resumePourLUsager.length() > LONGUEUR_MAXIMALE_DU_RESUME_USAGER) {
            throw new RegleMetierViolee("refus.domaine.interpretation.resume-usager-caracteres-dela-cesse-etre-lu",
                    "Résumé pour l'usager de {{resumePourLUsager}} caractères : au-delà de {{longueurMaximaleDuResumeUsager}}, il cesse d'être lu.",
                    ParametreDeRefus.texte("resumePourLUsager", String.valueOf(resumePourLUsager.length())),
                    ParametreDeRefus.texte("longueurMaximaleDuResumeUsager", String.valueOf(LONGUEUR_MAXIMALE_DU_RESUME_USAGER)));
        }
        if (signature == null || signature.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-nomme-redacteur-lecture-dont-ignore-auteur",
                    "Une synthèse nomme son rédacteur : une lecture dont on ignore l'auteur ne peut "
                            + "être pondérée par celui qui la lit.");
        }
        observations = observations == null ? List.of() : List.copyOf(observations);
        pistes = pistes == null ? List.of() : List.copyOf(pistes);
        recommandations = recommandations == null ? List.of() : List.copyOf(recommandations);

        if (niveau != NiveauDePreoccupation.RIEN_A_SIGNALER && observations.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.preoccupation-sans-aucune-observation-dit-quoi-porte",
                    "Une préoccupation sans aucune observation ne dit pas sur quoi elle porte.");
        }
        if (niveau.exigeUneConduiteATenir() && recommandations.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.sans-aucune-suite-proposee-laisse-constat-inquietant",
                    "« {{niveau}} » sans aucune suite proposée laisse un constat inquiétant sans prise.",
                    ParametreDeRefus.texte("niveau", String.valueOf(niveau.libelle())));
        }
        resume = resume.strip();
        resumePourLUsager = resumePourLUsager.strip();
        signature = signature.strip();
    }

    /** Ce qui a demandé la lecture. */
    public enum Declencheur {
        QUESTIONNAIRE_REPONDU("Réponse à un questionnaire"),
        DEMANDE_PROFESSIONNELLE("Demande d'une personne soignante"),
        DEMANDE_USAGER("Demande de l'usager depuis son espace");

        private final String libelle;

        Declencheur(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }

    /**
     * Assemble une synthèse à partir d'une rédaction et de la fenêtre effectivement lue.
     *
     * <p>La fenêtre et le nombre de sources viennent des {@link DonneesAInterpreter données}, jamais
     * du rédacteur : un rédacteur qui déclarerait lui-même avoir lu quarante mesures rendrait la
     * traçabilité invérifiable.
     */
    public static SyntheseClinique produire(DonneesAInterpreter donnees, Redaction redaction,
                                            Declencheur declencheur, Instant maintenant) {
        Objects.requireNonNull(donnees, "Les données lues sont obligatoires.");
        Objects.requireNonNull(redaction, "La rédaction est obligatoire.");
        if (!donnees.estInterpretable()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.aucune-mesure-reponse-ni-alerte-periode-rien",
                    "Aucune mesure, réponse ni alerte sur la période : il n'y a rien à interpréter.");
        }
        return new SyntheseClinique(UUID.randomUUID(), donnees.usager(), donnees.etablissement(),
                declencheur, maintenant, donnees.debut(), donnees.fin(), donnees.nombreDeSources(),
                redaction.niveau(), redaction.resume(), redaction.resumePourLUsager(),
                redaction.observations(), redaction.pistes(), redaction.recommandations(),
                redaction.signature(), null);
    }

    /**
     * Contenu libre d'une synthèse, tel qu'un rédacteur le produit.
     *
     * <p>Séparé de l'agrégat à dessein : un adaptateur ne peut ni fabriquer un identifiant, ni
     * dater, ni déclarer une revue, ni prétendre avoir lu plus de données qu'il n'en a reçu.
     */
    public record Redaction(NiveauDePreoccupation niveau, String resume, String resumePourLUsager,
                            List<Observation> observations, List<PisteClinique> pistes,
                            List<Recommandation> recommandations, String signature) {
    }

    /** Applique une revue. Une synthèse déjà statuée ne se restatue pas. */
    public SyntheseClinique statuer(RevueProfessionnelle nouvelleRevue) {
        Objects.requireNonNull(nouvelleRevue, "La revue est obligatoire.");
        if (revue != null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-deja-ete-statuee-relire-produit-nouvelle",
                    "Cette synthèse a déjà été statuée par {{revue}} : la relire produit une nouvelle lecture, elle ne réécrit pas la précédente.",
                    ParametreDeRefus.texte("revue", String.valueOf(revue.auteur())));
        }
        if (nouvelleRevue.faiteA().isBefore(redigeeA)) {
            throw new RegleMetierViolee("refus.domaine.interpretation.revue-precede-synthese-statue",
                    "Une revue ne précède pas la synthèse qu'elle statue.");
        }
        return new SyntheseClinique(identifiant, usager, etablissement, declencheur, redigeeA,
                fenetreDebut, fenetreFin, sourcesLues, niveau, resume, resumePourLUsager,
                observations, pistes, recommandations, signature, nouvelleRevue);
    }

    /**
     * Recommandation que l'on s'apprête à convertir en tâche.
     *
     * <p>Seulement sur une synthèse <strong>opposable</strong> : c'est le point où une lecture
     * automatique produirait un effet réel dans la file de travail d'une équipe. Avant revue,
     * l'ouvrir reviendrait à laisser un rédacteur assigner du travail à des soignants.
     */
    public Recommandation recommandationARetenir(int rang) {
        if (!estOpposable()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.lecture-ete-validee-peut-ouvrir-tache-relisez",
                    "Cette lecture n'a pas été validée : elle ne peut pas ouvrir de tâche. "
                            + "Relisez-la d'abord.");
        }
        if (rang < 0 || rang >= recommandations.size()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.synthese-propose-suite-rang",
                    "Cette synthèse ne propose pas de suite au rang {{rang}}.",
                    ParametreDeRefus.texte("rang", String.valueOf(rang)));
        }
        return recommandations.get(rang);
    }

    public Optional<RevueProfessionnelle> revueEventuelle() {
        return Optional.ofNullable(revue);
    }

    public boolean estStatuee() {
        return revue != null;
    }

    /**
     * La synthèse peut-elle fonder une décision consignée — ouverture de tâche, note d'intervention ?
     *
     * <p>Uniquement après validation ou correction par une personne soignante. C'est la barrière qui
     * empêche une lecture automatique de produire des effets par elle-même.
     */
    public boolean estOpposable() {
        return revue != null && revue.statut() != RevueProfessionnelle.Statut.ECARTEE;
    }

    /** La lecture est-elle encore présentable comme l'état courant du dossier ? */
    public boolean estPerimee(Instant maintenant) {
        return maintenant.isAfter(redigeeA.plus(DUREE_DE_PERTINENCE));
    }

    /**
     * Ce que l'usager voit de sa propre synthèse, dans son espace et dans l'application mobile.
     *
     * <p>Deux restrictions, et il faut dire pourquoi :
     *
     * <ul>
     *   <li><strong>rien avant la revue</strong>. Présenter à une personne, sur son téléphone, une
     *       lecture automatique évoquant une décompensation possible, avant qu'aucun soignant ne
     *       l'ait vue, c'est lui laisser une nuit d'inquiétude devant une phrase que personne ne
     *       peut lui expliquer ;</li>
     *   <li><strong>jamais les pistes cliniques</strong>. Ce sont des hypothèses de travail entre
     *       soignants, assorties d'éléments à vérifier ; hors de ce cadre elles se lisent comme un
     *       verdict. L'usager reçoit ce qui le concerne : ce qui a été observé, ce qui est proposé,
     *       et qui l'a relu.</li>
     * </ul>
     */
    public Optional<ExtraitPourUsager> extraitPourLUsager() {
        if (revue == null || revue.statut() == RevueProfessionnelle.Statut.ECARTEE) {
            return Optional.empty();
        }
        return Optional.of(new ExtraitPourUsager(identifiant, redigeeA, niveau, resumePourLUsager,
                recommandations, revue.auteur(), revue.commentaire()));
    }

    /** Vue restreinte d'une synthèse relue, destinée à l'usager lui-même. */
    /**
     * Vue restreinte d'une synthèse relue, destinée à l'usager lui-même.
     *
     * <p>Sans les <strong>observations</strong>, et ce n'est pas un oubli : elles citent les valeurs
     * et le seuil appliqué, parce qu'elles servent à une personne soignante qui doit pouvoir
     * contredire la machine. Ce n'est pas le travail de l'usagère, et « saturation à 84 %, hors des
     * bornes ≥ 92 » est exactement la phrase que son espace est fait pour ne pas afficher.
     *
     * <p>Sans les <strong>pistes</strong> non plus — elles n'y ont jamais figuré : une hypothèse à
     * confirmer par examen clinique, lue seule chez soi, ne se distingue pas d'un diagnostic.
     */
    public record ExtraitPourUsager(UUID identifiant, Instant redigeeA, NiveauDePreoccupation niveau,
                                    String resume, List<Recommandation> recommandations,
                                    String reluPar, String commentaireDuRelecteur) {
    }

    /** Libellé d'état destiné à l'écran, revue comprise. */
    public String etatLisible() {
        if (revue == null) {
            return "En attente de revue";
        }
        return switch (revue.statut()) {
            case VALIDEE -> "Validée par " + revue.auteur();
            case CORRIGEE -> "Corrigée par " + revue.auteur();
            case ECARTEE -> "Écartée par " + revue.auteur();
        };
    }
}
