package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Un gabarit de plan d'intervention (critère 4.2 du Devis, ADR-0142) : les sections d'un plan normé — constats
 * d'évaluation et directives infirmières du PTI, besoins, objectifs, moyens, responsables et échéances du PII ou du
 * PSI —, dans leur ordre, avec leurs champs, leurs obligations et leurs libellés français et anglais.
 *
 * <p>L'établissement l'importe et l'active pour un type de plan : un plan normé s'adopte sans développement. Le
 * gabarit est une <strong>configuration versionnée en ajout seul</strong>, comme les référentiels : chaque import
 * sous un même code en ajoute une version, et chaque version de plan cite celle qui l'a structurée — changer le
 * gabarit ne réécrit aucun plan.
 *
 * <p>La plateforme ne livre aucun gabarit en vigueur : les gabarits de départ du dépôt reproduisent une structure
 * publique et se marquent « à confirmer par l'organisme » ({@link Presentation#estAConfirmer()}).
 */
public record GabaritDePlan(UUID identifiant, IdentifiantEtablissement etablissement, ReferenceDeGabarit reference,
                            Presentation presentation, List<SectionDuGabarit> sections, SignatureDeVersion definition) {

    static final int SECTIONS_MAXIMUM = 20;
    private static final int SOURCE_MAXIMALE = 500;

    /** Le nom du gabarit, d'où sa structure est tirée, et s'il attend la confirmation de l'organisme. */
    public record Presentation(Libelles libelles, Optional<String> source, boolean estAConfirmer) {

        public Presentation {
            if (libelles == null) {
                throw new RegleMetierViolee("refus.domaine.plan.gabarit-porte-son-nom",
                        "Un gabarit de plan porte son nom, en français au moins.");
            }
            source = TexteDuPlan.facultatif(source, "La source du gabarit", SOURCE_MAXIMALE);
        }
    }

    /** Ce qu'un import fixe; la version, l'auteur et l'instant viennent de l'import lui-même. */
    public record Definition(Presentation presentation, List<SectionDuGabarit> sections) {
    }

    public GabaritDePlan {
        if (identifiant == null || etablissement == null || reference == null || presentation == null
                || definition == null) {
            throw new RegleMetierViolee("refus.domaine.plan.gabarit-porte-identite",
                    "Un gabarit de plan porte son identifiant, son établissement, sa version, son nom et son auteur.");
        }
        sections = List.copyOf(Objects.requireNonNullElse(sections, List.of()));
        exigerDesSections(sections);
    }

    private static void exigerDesSections(List<SectionDuGabarit> sections) {
        if (sections.isEmpty() || sections.size() > SECTIONS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.plan.gabarit-porte-1-20-sections",
                    "Un gabarit de plan porte de 1 à 20 sections.");
        }
        Set<String> codes = new HashSet<>();
        for (SectionDuGabarit section : sections) {
            if (!codes.add(section.code())) {
                throw new RegleMetierViolee("refus.domaine.plan.section-figure-deux-fois",
                        "La section « {{section}} » figure deux fois dans le gabarit.",
                        ParametreDeRefus.texte("section", section.code()));
            }
        }
        if (sections.stream().filter(section -> section.nature() == NatureDeSection.ELEMENTS).count() > 1) {
            throw new RegleMetierViolee("refus.domaine.plan.une-seule-section-elements",
                    "Un gabarit de plan a au plus une section d'éléments.");
        }
    }

    /**
     * Définit une version du gabarit : la première si aucune n'existe sous ce code, la suivante sinon. La précédente
     * reste, inchangée.
     */
    public static GabaritDePlan definir(UUID identifiant, IdentifiantEtablissement etablissement, String code,
                                        Definition definition, Optional<GabaritDePlan> precedent,
                                        SignatureDeVersion signature) {
        String retenu = CodeDeGabarit.exiger(code);
        if (precedent.filter(anterieur -> !anterieur.etablissement().equals(etablissement)
                || !anterieur.code().equals(retenu)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.plan.version-precedente-meme-gabarit-plan",
                    "La version précédente doit être celle du même gabarit de plan.");
        }
        int version = precedent.map(anterieur -> anterieur.reference().version() + 1).orElse(1);
        return new GabaritDePlan(identifiant, etablissement, new ReferenceDeGabarit(retenu, version),
                definition.presentation(), definition.sections(), signature);
    }

    public String code() {
        return reference.code();
    }

    public int version() {
        return reference.version();
    }

    /** La section de ce code, si le gabarit la prévoit. */
    public Optional<SectionDuGabarit> section(String code) {
        return sections.stream().filter(section -> section.code().equals(code)).findFirst();
    }

    /** La section des éléments, si le gabarit en prévoit une. */
    public Optional<SectionDuGabarit> sectionDesElements() {
        return sections.stream().filter(section -> section.nature() == NatureDeSection.ELEMENTS).findFirst();
    }

    /**
     * Refuse une version de plan que ce gabarit n'admet pas, en disant quelle rubrique ou quel champ et pourquoi :
     * section obligatoire vide, rubrique ou champ inconnus, champ obligatoire absent ou mal formé, clôture dans un
     * registre qui ne se clôt pas.
     */
    public void exigerConforme(VersionDuPlan version) {
        exigerLesElements(version.elements());
        version.registres().entrees().forEach(this::exigerLInscription);
        for (SectionDuGabarit section : sections) {
            boolean vide = section.nature() == NatureDeSection.ELEMENTS ? version.elements().isEmpty()
                    : version.registres().entrees().stream().noneMatch(entree -> entree.section().equals(section.code()));
            if (section.estObligatoire() && vide) {
                throw new RegleMetierViolee("refus.domaine.plan.section-obligatoire-vide",
                        "« {{section}} » est obligatoire dans ce plan : inscrivez-y au moins une entrée.",
                        ParametreDeRefus.texte("section", section.libelle()));
            }
        }
    }

    /**
     * Ce qui manque à un élément pour chaque champ qu'une section peut rendre obligatoire. Le résultat atteint n'y
     * figure pas : le modèle l'exige déjà de tout élément atteint, et un élément actif n'en a pas encore.
     */
    private static final Map<String, Predicate<ElementDuPlan>> MANQUES = Map.of(
            "responsables", element -> element.responsables().isEmpty(),
            "echeance", element -> element.suivi().echeance().isEmpty(),
            "resultat-attendu", element -> element.suivi().resultats().attendu().isEmpty());

    private void exigerLesElements(List<ElementDuPlan> elements) {
        Optional<SectionDuGabarit> section = sectionDesElements();
        if (section.isEmpty()) {
            if (!elements.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.plan.gabarit-sans-elements",
                        "Ce plan ne prévoit pas d'objectifs ni d'éléments : consignez son contenu dans ses rubriques.");
            }
            return;
        }
        SectionDuGabarit grille = section.get();
        MANQUES.forEach((champ, manque) -> elements.stream()
                .filter(element -> grille.exige(champ) && manque.test(element)).findFirst()
                .ifPresent(element -> {
                    throw new RegleMetierViolee("refus.domaine.plan.champ-element-exige-par-gabarit",
                            "Ce plan exige « {{champ}} » pour chaque élément : « {{objectif}} » ne le précise pas.",
                            ParametreDeRefus.texte("champ", grille.libelleDe(champ)),
                            ParametreDeRefus.texte("objectif", element.objectif()));
                }));
    }

    private void exigerLInscription(EntreeDeRegistre entree) {
        SectionDuGabarit rubrique = section(entree.section())
                .filter(section -> section.nature() == NatureDeSection.REGISTRE)
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.plan.rubrique-inconnue-gabarit",
                        "La rubrique « {{section}} » n'existe pas dans ce gabarit.",
                        ParametreDeRefus.texte("section", entree.section())));
        entree.valeurs().keySet().stream().filter(champ -> rubrique.champ(champ).isEmpty()).findFirst()
                .ifPresent(champ -> {
                    throw new RegleMetierViolee("refus.domaine.plan.champ-inconnu-rubrique",
                            "Le champ « {{champ}} » n'existe pas dans la rubrique « {{section}} ».",
                            ParametreDeRefus.texte("champ", champ), ParametreDeRefus.texte("section", rubrique.libelle()));
                });
        rubrique.champs().forEach(champ -> exigerLeChamp(rubrique, champ, entree));
        if (entree.estClose() && rubrique.cloture().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.plan.rubrique-sans-cloture",
                    "Les inscriptions de la rubrique « {{section}} » ne se closent pas.",
                    ParametreDeRefus.texte("section", rubrique.libelle()));
        }
    }

    private static void exigerLeChamp(SectionDuGabarit rubrique, ChampDuGabarit champ, EntreeDeRegistre entree) {
        String valeur = entree.valeurs().get(champ.code());
        if (valeur == null && champ.estObligatoire()) {
            throw new RegleMetierViolee("refus.domaine.plan.champ-obligatoire-rubrique",
                    "« {{champ}} » est obligatoire dans la rubrique « {{section}} » (inscription {{numero}}).",
                    ParametreDeRefus.texte("champ", champ.libelle()),
                    ParametreDeRefus.texte("section", rubrique.libelle()),
                    ParametreDeRefus.nombre("numero", entree.numero()));
        }
        if (valeur != null && !champ.nature().admet(valeur)) {
            throw new RegleMetierViolee("refus.domaine.plan.champ-mal-forme",
                    "« {{champ}} » attend une {{nature}} : « {{valeur}} » n'en est pas une.",
                    ParametreDeRefus.texte("champ", champ.libelle()),
                    ParametreDeRefus.texte("nature", champ.nature().enClair()),
                    ParametreDeRefus.texte("valeur", valeur));
        }
    }
}
