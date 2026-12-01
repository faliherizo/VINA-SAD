package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * L'accès au détail d'un indicateur (critère 11.2 du Devis, ADR-0034) : quelles colonnes du rapport
 * désignent une ligne agrégée, et ce que montre la liste des éléments qu'elle compte.
 *
 * <p>Seuls les rapports dont chaque ligne compte des éléments <em>nominatifs et rattachés à une équipe</em>
 * offrent un détail : c'est ce qui permet de le borner à la portée d'équipe de la personne, comme la liste
 * d'origine. Les délais des demandes (2.3) en sont le premier, les usagers en attente d'un premier service (Q33,
 * ADR-0175) le second; les autres rapports agrègent des actes ou
 * des appareils et n'en offrent pas encore.
 *
 * @param dimensions colonnes du rapport dont les valeurs désignent la ligne forée, dans leur ordre
 * @param colonnes   colonnes du détail; l'usager et l'équipe sont toujours les deux premières
 * @param chemin     écran d'un élément, où {@code {reference}} est remplacé par sa référence
 */
public record DetailOffert(TypeRapport type, List<String> dimensions, List<TypeRapport.ColonneRapport> colonnes,
                           String chemin) {

    /** Au-delà, la liste se lit mal et la période doit être resserrée. */
    public static final int LIGNES_AU_PLUS = 500;

    private static final DetailOffert DELAIS_DES_DEMANDES = new DetailOffert(TypeRapport.DELAIS_DES_DEMANDES,
            List.of("service", "territoire", "intervalle"), List.of(
            new TypeRapport.ColonneRapport("usager", "Usager visé par la demande", "texte"),
            new TypeRapport.ColonneRapport("equipe", "Équipe qui porte la demande", "texte"),
            new TypeRapport.ColonneRapport("recue_a", "Réception de la demande (UTC)", "horodatage"),
            new TypeRapport.ColonneRapport("jalon_a", "Jalon atteint (UTC) : assignation, première intervention "
                    + "ou prise en charge selon l'intervalle", "horodatage"),
            new TypeRapport.ColonneRapport("delai_heures", "Délai entre la réception et le jalon", "décimal")),
            "/demandes/{reference}");

    /*
     * Addenda 1, Q33 (ADR-0175) : derrière une ligne des usagers en attente, les demandes qui attendent encore leur
     * premier service à la fin de la période, la plus ancienne d'abord.
     */
    private static final DetailOffert USAGERS_EN_ATTENTE = new DetailOffert(
            TypeRapport.USAGERS_EN_ATTENTE_PREMIER_SERVICE, List.of("niveau", "regroupement"), List.of(
            new TypeRapport.ColonneRapport("usager", "Usager visé par la demande", "texte"),
            new TypeRapport.ColonneRapport("equipe", "Équipe qui porte la demande", "texte"),
            new TypeRapport.ColonneRapport("recue_a", "Réception de la demande (UTC) : début de l'attente",
                    "horodatage"),
            new TypeRapport.ColonneRapport("service", "Service demandé : sa liste d'attente", "texte"),
            new TypeRapport.ColonneRapport("priorite", "Priorité de la demande à la date", "texte"),
            new TypeRapport.ColonneRapport("attente_jours", "Attente en cours à la date, en jours", "décimal"),
            new TypeRapport.ColonneRapport("inscrite_en_liste", "Inscrite sur la liste d'attente de son service",
                    "booléen")),
            "/demandes/{reference}");

    public DetailOffert {
        dimensions = List.copyOf(dimensions);
        colonnes = List.copyOf(colonnes);
    }

    /** Le détail que ce rapport offre, s'il en offre un. */
    public static Optional<DetailOffert> de(TypeRapport type) {
        return switch (type) {
            case DELAIS_DES_DEMANDES -> Optional.of(DELAIS_DES_DEMANDES);
            case USAGERS_EN_ATTENTE_PREMIER_SERVICE -> Optional.of(USAGERS_EN_ATTENTE);
            default -> Optional.empty();
        };
    }

    /** Le détail de ce rapport, ou le refus motivé s'il n'en offre pas. */
    public static DetailOffert exiger(TypeRapport type) {
        return de(type).orElseThrow(() -> new RegleMetierViolee("refus.domaine.rapport.rapport-offre-detail-lignes-comptent-elements-nominatifs",
                "Le rapport « {{type}} » n'offre pas de détail : ses lignes ne comptent pas d'éléments nominatifs.",
                ParametreDeRefus.texte("type", String.valueOf(type.code()))));
    }

    /**
     * La ligne forée, désignée par la valeur de chacune des dimensions — ni plus, ni moins. Une valeur
     * vide est admise (un territoire non rattaché s'affiche vide); une valeur absente ne l'est pas.
     */
    public Map<String, String> ligne(Map<String, String> valeurs) {
        if (valeurs == null || !valeurs.keySet().equals(new java.util.HashSet<>(dimensions))) {
            throw new RegleMetierViolee("refus.domaine.rapport.ligne-detail-designe-colonnes",
                    "La ligne d'un détail se désigne par ses colonnes {{dimensions}}.",
                    ParametreDeRefus.texte("dimensions", String.valueOf(dimensions)));
        }
        Map<String, String> ligne = new LinkedHashMap<>();
        for (String dimension : dimensions) {
            String valeur = valeurs.get(dimension) == null ? "" : valeurs.get(dimension).strip();
            if (valeur.length() > 200) {
                throw new RegleMetierViolee("refus.domaine.rapport.valeur-depasse-200-caracteres",
                        "La valeur de « {{dimension}} » ne dépasse pas 200 caractères.",
                        ParametreDeRefus.texte("dimension", String.valueOf(dimension)));
            }
            ligne.put(dimension, valeur);
        }
        return ligne;
    }
}
