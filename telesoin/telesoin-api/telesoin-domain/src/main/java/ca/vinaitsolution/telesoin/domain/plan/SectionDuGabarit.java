package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Une section d'un gabarit de plan (ADR-0142) : une rubrique nommée, obligatoire ou non, et ses champs dans l'ordre.
 *
 * <p>Une section d'<em>éléments</em> renomme et rend obligatoires les champs que le modèle des éléments connaît déjà
 * ({@link #CHAMPS_D_ELEMENT}) — le « besoin » du PII est la problématique de l'élément —; elle n'en invente pas. Une
 * section en <em>registre</em> définit librement ses champs et, si ses inscriptions se closent, le libellé de la
 * clôture (« Résolu / satisfait », « Cessée »).
 *
 * @param cloture libellés de la clôture d'une inscription, pour un registre dont les inscriptions se closent
 */
public record SectionDuGabarit(String code, Libelles libelles, NatureDeSection nature, boolean estObligatoire,
                               List<ChampDuGabarit> champs, Optional<Libelles> cloture) {

    /** Champs d'un registre, au plus. */
    static final int CHAMPS_MAXIMUM = 20;

    /** Les champs d'un élément de plan, par code, avec leur nature. */
    public static final Map<String, NatureDeChamp> CHAMPS_D_ELEMENT = Map.of(
            "problematique", NatureDeChamp.TEXTE, "objectif", NatureDeChamp.TEXTE, "moyens", NatureDeChamp.TEXTE,
            "responsables", NatureDeChamp.TEXTE, "echeance", NatureDeChamp.DATE,
            "resultat-attendu", NatureDeChamp.TEXTE, "resultat-atteint", NatureDeChamp.TEXTE);

    /** Ce que tout élément porte, gabarit ou non : un gabarit ne peut que les renommer. */
    static final Set<String> TOUJOURS_EXIGES = Set.of("problematique", "objectif", "moyens");

    public SectionDuGabarit {
        code = CodeDeGabarit.exiger(code);
        if (libelles == null || nature == null) {
            throw new RegleMetierViolee("refus.domaine.plan.section-gabarit-porte-libelles-nature",
                    "Une section de gabarit porte ses libellés et sa nature.");
        }
        champs = List.copyOf(Objects.requireNonNullElse(champs, List.of()));
        cloture = Objects.requireNonNullElse(cloture, Optional.empty());
        exigerDesCodesUniques(libelles, champs);
        if (nature == NatureDeSection.ELEMENTS) {
            exigerLesChampsDElement(libelles, champs, cloture);
        } else {
            exigerLesChampsDuRegistre(libelles, champs);
        }
    }

    private static void exigerDesCodesUniques(Libelles libelles, List<ChampDuGabarit> champs) {
        Set<String> vus = new HashSet<>();
        for (ChampDuGabarit champ : champs) {
            if (!vus.add(champ.code())) {
                throw new RegleMetierViolee("refus.domaine.plan.champ-figure-deux-fois-section",
                        "Le champ « {{champ}} » figure deux fois dans la section « {{section}} ».",
                        ParametreDeRefus.texte("champ", champ.code()),
                        ParametreDeRefus.texte("section", libelles.francais()));
            }
        }
    }

    private static void exigerLesChampsDElement(Libelles libelles, List<ChampDuGabarit> champs,
                                                Optional<Libelles> cloture) {
        if (cloture.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.plan.elements-sans-cloture",
                    "Les éléments d'un plan ne se closent pas : ils sont atteints ou cessés.");
        }
        for (ChampDuGabarit champ : champs) {
            if (CHAMPS_D_ELEMENT.get(champ.code()) != champ.nature()) {
                throw new RegleMetierViolee("refus.domaine.plan.champ-element-inconnu-ou-autre-nature",
                        "« {{champ}} » n'est pas un champ d'élément de cette nature : la section « {{section}} » "
                        + "renomme problematique, objectif, moyens, responsables, echeance (date), "
                        + "resultat-attendu ou resultat-atteint.",
                        ParametreDeRefus.texte("champ", champ.code()),
                        ParametreDeRefus.texte("section", libelles.francais()));
            }
            if (TOUJOURS_EXIGES.contains(champ.code()) && !champ.estObligatoire()) {
                throw new RegleMetierViolee("refus.domaine.plan.champ-element-toujours-exige",
                        "« {{champ}} » est toujours exigé d'un élément : un gabarit peut le renommer, non le rendre "
                        + "facultatif.", ParametreDeRefus.texte("champ", champ.code()));
            }
        }
    }

    private static void exigerLesChampsDuRegistre(Libelles libelles, List<ChampDuGabarit> champs) {
        if (champs.isEmpty() || champs.size() > CHAMPS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.plan.registre-porte-1-20-champs",
                    "La section « {{section}} » porte de 1 à 20 champs.",
                    ParametreDeRefus.texte("section", libelles.francais()));
        }
    }

    /** Le libellé français, celui que citent les refus. */
    public String libelle() {
        return libelles.francais();
    }

    /** Le champ de ce code, s'il figure dans la section. */
    public Optional<ChampDuGabarit> champ(String code) {
        return champs.stream().filter(champ -> champ.code().equals(code)).findFirst();
    }

    /** Vrai si la section rend ce champ obligatoire. */
    public boolean exige(String code) {
        return champ(code).filter(ChampDuGabarit::estObligatoire).isPresent();
    }

    /** Le libellé de ce champ dans la section, ou le code s'il n'y figure pas. */
    String libelleDe(String code) {
        return champ(code).map(ChampDuGabarit::libelle).orElse(code);
    }
}
