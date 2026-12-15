package ca.vinaitsolution.telesoin.infrastructure.interpretation;

import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.TextBlockParam;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.time.Duration;
import java.util.List;

/**
 * Rédacteur distant : un modèle de langage spécialisé par consigne, jamais par entraînement.
 *
 * <p>Adaptateur <strong>optionnel</strong> — le rédacteur par défaut est
 * {@link InterpreteCliniqueLocal}, qui ne transmet rien hors du parc. Celui-ci ne s'active que si la
 * configuration le désigne, parce qu'il suppose une décision d'établissement : des renseignements de
 * santé — dépouillés de tout identifiant direct, mais des renseignements de santé tout de même —
 * quittent l'infrastructure.
 *
 * <p>Trois précautions tiennent tout l'adaptateur :
 *
 * <ul>
 *   <li>la <strong>sortie est contrainte par schéma</strong>. Le modèle ne rend pas du texte libre
 *       que l'on découperait ensuite : il remplit une structure, et ce qui n'y entre pas n'existe
 *       pas. C'est ce qui rend impossible la phrase de conclusion glissée hors cadre ;</li>
 *   <li>un <strong>refus du modèle n'est jamais rattrapé</strong> par un modèle de repli. En
 *       contexte clinique, produire quand même une lecture avec un rédacteur qu'on n'a pas choisi
 *       serait pire que ne rien produire : la signature affichée ne correspondrait plus à ce qui a
 *       été validé par l'établissement ;</li>
 *   <li>toute anomalie — panne, quota, réponse non conforme — devient
 *       {@link InterpretationIndisponible}. L'écran dit alors que le service manque ; il n'invente
 *       rien pour combler.</li>
 * </ul>
 */
public class InterpreteCliniqueClaude implements InterpreteClinique {

    /**
     * Le modèle le plus capable de la famille courante.
     *
     * <p>Le choix n'est pas d'économie : une lecture clinique erronée coûte un déplacement inutile,
     * ou pire, une décompensation manquée. Le coût par appel est sans commune mesure.
     */
    static final String MODELE = "claude-opus-5";

    /**
     * Consigne du rédacteur.
     *
     * <p>Stable d'un appel à l'autre, donc mise en cache côté serveur : sur quatre cents usagers
     * relus quotidiennement, le préfixe se paie une fois par heure et non une fois par lecture.
     * Toute interpolation ici — une date, un nom d'usager — annulerait la mise en cache.
     */
    static final String CONSIGNE = """
            Vous assistez le personnel soignant d'un service québécois de télésoin à domicile \
            (suivi à distance de personnes âgées ou atteintes de maladies chroniques : MPOC, \
            insuffisance cardiaque, diabète, hypertension).

            Vous recevez une fenêtre de dossier : mesures transmises par des objets connectés ou \
            saisies, réponses à des questionnaires de symptômes, alertes produites par les seuils du \
            protocole, et adhésion aux mesures attendues. La personne n'est identifiée que par son \
            âge et son sexe.

            Votre travail est d'aider à interpréter ces données : relier des signes entre eux, \
            signaler ce qui mérite un regard, proposer des pistes d'explication et les vérifications \
            qui les trancheraient.

            Règles impératives :
            1. Vous ne posez aucun diagnostic et ne prescrivez rien. Vous proposez des pistes, \
            chacune assortie d'éléments cliniques à vérifier.
            2. Chaque observation cite les données qui la fondent — valeurs, dates, seuils, \
            réponses — de façon qu'un soignant puisse la recouper en quelques secondes.
            3. Vous ne parlez que de ce qui figure dans la fenêtre reçue. Vous n'inventez ni \
            antécédent, ni médication, ni valeur. S'il manque une donnée pour conclure, dites-le \
            comme élément à vérifier.
            4. Un écart isolé au seuil n'est pas une tendance ; dites-le lorsque c'est le cas.
            5. Distinguez toujours ce qui relève de la santé de ce qui relève de la technique : une \
            mesure prise mais reçue en retard signale une passerelle ou un réseau, non un symptôme.
            6. Le degré de préoccupation le plus élevé exige une conduite à tenir : ne le retenez \
            que si vous proposez au moins une suite avec un délai.
            7. Français du Québec, vouvoiement, phrases courtes. Aucun terme technique sans son \
            équivalent courant. Le résumé tient en quelques phrases : il est lu entre deux visites.
            8. Vous écrivez **deux fois le même constat**, pour deux lecteurs différents.
               - « resume » s'adresse à une infirmière, un médecin ou un pilote clinique : le \
            vocabulaire clinique y est à sa place.
               - « resumePourLUsager » s'adresse à la personne suivie, qui le lira chez elle, seule, \
            sans personne pour l'expliquer. Ni « seuil », ni « alerte », ni « protocole », ni valeur \
            chiffrée, ni nom de paramètre. Ce n'est pas une version édulcorée : c'est le même fait, \
            dit autrement. N'inquiétez pas sans dire quoi faire ; ne rassurez pas au-delà de ce que \
            les données permettent.
            """;

    private static final long JETONS_MAXIMUM = 16000L;

    private final AnthropicClient client;
    private final String modele;

    public InterpreteCliniqueClaude(AnthropicClient client, String modele) {
        this.client = client;
        this.modele = modele == null || modele.isBlank() ? MODELE : modele;
    }

    @Override
    public String signature() {
        return "Modèle " + modele + " (Anthropic), consigne VINA TÉLÉSOIN v1";
    }

    @Override
    public boolean transmetHorsDuParc() {
        return true;
    }

    /** Un modèle de langage : la rédaction est un usage d'IA soumis à l'autorisation (10.26). */
    @Override
    public boolean estFondeSurUnModele() {
        return true;
    }

    @Override
    public SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees) {
        StructuredMessageCreateParams<RedactionJson> parametres = MessageCreateParams.builder()
                .model(modele)
                .maxTokens(JETONS_MAXIMUM)
                .systemOfTextBlockParams(List.of(TextBlockParam.builder()
                        .text(CONSIGNE)
                        .cacheControl(CacheControlEphemeral.builder().build())
                        .build()))
                .outputConfig(RedactionJson.class)
                .addUserMessage(donnees.exposeSansIdentifiantDirect())
                .build();

        StructuredMessage<RedactionJson> reponse;
        try {
            reponse = client.messages().create(parametres);
        } catch (AnthropicServiceException erreur) {
            throw new InterpretationIndisponible(
                    "Le rédacteur distant n'a pas répondu : " + erreur.getClass().getSimpleName(),
                    erreur);
        } catch (RuntimeException erreur) {
            throw new InterpretationIndisponible(
                    "Appel au rédacteur distant impossible.", erreur);
        }

        return versDomaine(extraire(reponse));
    }

    /**
     * Sort la structure du message rendu.
     *
     * <p>La trousse ne lit le JSON qu'à la demande, ici : un serveur qui ignore la contrainte de
     * schéma et rend du texte libre fait échouer cette lecture. Elle devient
     * {@link InterpretationIndisponible}, comme toute autre anomalie, au lieu de sortir de
     * l'adaptateur comme une erreur de la trousse. Cette erreur n'est pas jointe en cause : son
     * message recopie la réponse entière du modèle, donc possiblement des renseignements de santé,
     * qui finiraient au journal technique.
     */
    private static RedactionJson extraire(StructuredMessage<RedactionJson> reponse) {
        try {
            return reponse.content().stream()
                    .flatMap(bloc -> bloc.text().stream())
                    .findFirst()
                    .map(bloc -> bloc.text())
                    .orElseThrow(() -> new InterpretationIndisponible(
                            "Le rédacteur distant n'a produit aucune lecture exploitable."));
        } catch (InterpretationIndisponible connue) {
            throw connue;
        } catch (RuntimeException illisible) {
            // Ce message est affiché tel quel à l'écran (503) : aucun nom technique ici.
            throw new InterpretationIndisponible(
                    "La lecture rendue par le rédacteur distant est illisible.");
        }
    }

    /**
     * Traduit la structure rendue en objets du domaine.
     *
     * <p>Les invariants — appui obligatoire, éléments à vérifier obligatoires, délai borné — sont
     * ceux du domaine : ils s'appliquent ici sans être réécrits. Une lecture qui les enfreint est
     * refusée plutôt que corrigée en silence ; corriger reviendrait à publier sous la signature du
     * modèle un texte que le modèle n'a pas produit.
     */
    private SyntheseClinique.Redaction versDomaine(RedactionJson rendue) {
        try {
            return new SyntheseClinique.Redaction(
                    rendue.niveau(),
                    rendue.resume(),
                    rendue.resumePourLUsager(),
                    liste(rendue.observations()).stream()
                            .map(observation -> new Observation(observation.sujet(),
                                    observation.constat(), observation.appui()))
                            .toList(),
                    liste(rendue.pistes()).stream()
                            .map(piste -> new PisteClinique(piste.intitule(), piste.raisonnement(),
                                    piste.certitude(), liste(piste.elementsAVerifier())))
                            .toList(),
                    liste(rendue.recommandations()).stream()
                            .map(recommandation -> new Recommandation(recommandation.libelle(),
                                    Duration.ofHours(Math.max(1, recommandation.delaiEnHeures())),
                                    recommandation.justification()))
                            .toList(),
                    signature());
        } catch (RegleMetierViolee refus) {
            throw new InterpretationIndisponible(
                    "La lecture rendue ne respecte pas les règles de la plateforme : "
                            + refus.getMessage(), refus);
        }
    }

    private static <T> List<T> liste(List<T> valeurs) {
        return valeurs == null ? List.of() : valeurs;
    }

    /** Structure imposée au rédacteur. Ce qui n'y figure pas ne peut pas être rendu. */
    record RedactionJson(
            @JsonPropertyDescription("Degré de préoccupation. A_EVALUER et A_EVALUER_SANS_DELAI "
                    + "exigent au moins une recommandation.")
            NiveauDePreoccupation niveau,

            @JsonPropertyDescription("Quelques phrases, 1200 caractères au plus, lisibles entre "
                    + "deux visites. Ni diagnostic, ni prescription. Destiné à l'équipe soignante : "
                    + "le vocabulaire clinique y est attendu.")
            String resume,

            @JsonPropertyDescription("Le même constat, adressé à la personne suivie elle-même. "
                    + "400 caractères au plus. Vouvoiement, phrases courtes. Interdits : « seuil », "
                    + "« hors norme », « alerte », « protocole », toute valeur chiffrée et tout nom "
                    + "de paramètre clinique. Dire ce qui a été regardé, ce qui en ressort, et que "
                    + "l'équipe va s'en occuper. Ne jamais alarmer sans indiquer quoi faire, et ne "
                    + "jamais rassurer au-delà de ce que les données permettent.")
            String resumePourLUsager,

            @JsonPropertyDescription("Constats élémentaires. Obligatoires dès que le niveau n'est "
                    + "pas RIEN_A_SIGNALER.")
            List<ObservationJson> observations,

            @JsonPropertyDescription("Pistes d'explication proposées. Peut être vide lorsque les "
                    + "données ne suggèrent rien de précis.")
            List<PisteJson> pistes,

            @JsonPropertyDescription("Suites proposées, avec leur délai en heures.")
            List<RecommandationJson> recommandations) {
    }

    record ObservationJson(
            @JsonPropertyDescription("Ce sur quoi porte le constat : un paramètre, un symptôme, "
                    + "l'adhésion, la connectivité.")
            String sujet,

            @JsonPropertyDescription("Ce qui est constaté, en une phrase.")
            String constat,

            @JsonPropertyDescription("Les données exactes qui le fondent : valeurs, dates, seuils, "
                    + "réponses citées. Obligatoire.")
            String appui) {
    }

    record PisteJson(
            @JsonPropertyDescription("Intitulé de la piste, formulé comme une hypothèse.")
            String intitule,

            @JsonPropertyDescription("Le raisonnement qui y conduit, à partir des seules données "
                    + "reçues.")
            String raisonnement,

            @JsonPropertyDescription("Degré de confiance déclaré.")
            PisteClinique.Certitude certitude,

            @JsonPropertyDescription("Éléments cliniques qui trancheraient la piste. Au moins un : "
                    + "une piste sans vérification est un diagnostic déguisé.")
            List<String> elementsAVerifier) {
    }

    record RecommandationJson(
            @JsonPropertyDescription("Ce qu'il y a à faire, à l'infinitif.")
            String libelle,

            @JsonPropertyDescription("Délai proposé en heures, entre 1 et 720.")
            int delaiEnHeures,

            @JsonPropertyDescription("L'observation à laquelle cette suite répond.")
            String justification) {
    }
}
