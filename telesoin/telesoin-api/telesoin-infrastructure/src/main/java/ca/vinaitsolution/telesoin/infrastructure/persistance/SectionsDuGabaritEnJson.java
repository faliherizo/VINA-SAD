package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import java.util.Optional;

/**
 * La structure d'un gabarit de plan telle que la colonne JSON {@code gabarit_de_plan.sections} la range (Liquibase
 * 193, ADR-0142), écrite et relue par ce code seul; les objets du domaine relus la revérifient.
 */
final class SectionsDuGabaritEnJson {

    private static final TypeReference<List<SectionLue>> SECTIONS = new TypeReference<>() {
    };

    /** Un champ tel que la colonne JSON le range. */
    record ChampLu(String code, String fr, String en, String nature, boolean obligatoire) {
    }

    /** Une section telle que la colonne JSON la range. */
    record SectionLue(String code, String fr, String en, String nature, boolean obligatoire, String clotureFr,
                      String clotureEn, List<ChampLu> champs) {
    }

    private SectionsDuGabaritEnJson() {
    }

    static String ecrire(List<SectionDuGabarit> sections) {
        return DocumentsJson.ecrire(sections.stream().map(SectionsDuGabaritEnJson::section).toList());
    }

    static List<SectionDuGabarit> lire(String colonne) {
        return DocumentsJson.lire(colonne, SECTIONS).stream().map(SectionsDuGabaritEnJson::section).toList();
    }

    private static SectionLue section(SectionDuGabarit section) {
        return new SectionLue(section.code(), section.libelles().francais(), section.libelles().anglais(),
                section.nature().name(), section.estObligatoire(),
                section.cloture().map(Libelles::francais).orElse(null),
                section.cloture().map(Libelles::anglais).orElse(null),
                section.champs().stream().map(champ -> new ChampLu(champ.code(), champ.libelles().francais(),
                        champ.libelles().anglais(), champ.nature().name(), champ.estObligatoire())).toList());
    }

    private static SectionDuGabarit section(SectionLue lue) {
        Optional<Libelles> cloture = Optional.ofNullable(lue.clotureFr())
                .map(francais -> new Libelles(francais, lue.clotureEn()));
        return new SectionDuGabarit(lue.code(), new Libelles(lue.fr(), lue.en()), NatureDeSection.valueOf(lue.nature()),
                lue.obligatoire(), lue.champs().stream().map(champ -> new ChampDuGabarit(champ.code(),
                new Libelles(champ.fr(), champ.en()), NatureDeChamp.valueOf(champ.nature()), champ.obligatoire()))
                .toList(), cloture);
    }
}
