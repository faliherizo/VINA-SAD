package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.ComparaisonDeVersions;
import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Ce que les écrans lisent des gabarits de plan et des inscriptions en registre (critère 4.2, ADR-0142). Les libellés
 * viennent en français et en anglais, tels que le gabarit les définit : l'écran choisit selon la langue de la
 * personne; l'anglais absent, il retombe sur le français.
 */
public final class VuesDesGabarits {

    private VuesDesGabarits() {
    }

    /** Un champ d'une section, dans l'ordre du gabarit. */
    public record VueChamp(String code, String libelle, String libelleAnglais, String nature, boolean obligatoire) {

        static VueChamp de(ChampDuGabarit champ) {
            return new VueChamp(champ.code(), champ.libelles().francais(), champ.libelles().anglais(),
                    champ.nature().name(), champ.estObligatoire());
        }
    }

    /**
     * Une section du gabarit; {@code cloture} est le libellé de la clôture d'une inscription, {@code null} pour une
     * section dont les inscriptions ne se closent pas.
     */
    public record VueSection(String code, String libelle, String libelleAnglais, String nature, boolean obligatoire,
                             String cloture, String clotureAnglais, List<VueChamp> champs) {

        static VueSection de(SectionDuGabarit section) {
            Optional<Libelles> cloture = section.cloture();
            return new VueSection(section.code(), section.libelles().francais(), section.libelles().anglais(),
                    section.nature().name(), section.estObligatoire(), cloture.map(Libelles::francais).orElse(null),
                    cloture.map(Libelles::anglais).orElse(null), section.champs().stream().map(VueChamp::de).toList());
        }
    }

    /** Une version d'un gabarit, ses sections dans l'ordre, et qui l'a importée. */
    public record VueGabarit(String code, int version, String libelle, String libelleAnglais, String source,
                             boolean aConfirmer, List<VueSection> sections, String definiPar, Instant definiA) {

        static VueGabarit de(GabaritDePlan gabarit) {
            GabaritDePlan.Presentation presentation = gabarit.presentation();
            return new VueGabarit(gabarit.code(), gabarit.version(), presentation.libelles().francais(),
                    presentation.libelles().anglais(), presentation.source().orElse(null),
                    presentation.estAConfirmer(), gabarit.sections().stream().map(VueSection::de).toList(),
                    gabarit.definition().par(), gabarit.definition().le());
        }
    }

    /**
     * Le gabarit qu'un type de plan suit, activé par qui et quand; {@code gabarit} et {@code version} sont nuls pour
     * un type rendu à sa forme libre.
     */
    public record VueActivation(String type, String libelleDuType, String gabarit, Integer version, String activePar,
                                Instant activeA) {
    }

    /** Ce que l'écran d'administration lit : toutes les versions de tous les gabarits, et les activations. */
    public record VueGabaritsDePlan(List<VueGabarit> versions, List<VueActivation> activations) {
    }

    /** L'aperçu d'un import : le gabarit tel qu'il serait enregistré, et la version qu'il remplacerait. */
    public record VueApercuDuGabarit(VueGabarit gabarit, Integer remplace) {
    }

    /** Le gabarit que suivra un plan ouvert de ce type, ou {@code null} : le type est en forme libre. */
    public record VueGabaritApplicable(VueGabarit gabarit) {
    }

    /** Une inscription en registre telle qu'une version du plan la porte. */
    public record VueInscription(String cle, String section, int numero, LocalDate inscriteLe, String initiales,
                                 Map<String, String> valeurs, LocalDate closeLe, String closePar) {

        static VueInscription de(EntreeDeRegistre entree) {
            return new VueInscription(entree.cle().toString(), entree.section(), entree.numero(),
                    entree.inscription().le(), entree.inscription().initiales(), entree.valeurs(),
                    entree.cloture().map(EntreeDeRegistre.Visa::le).orElse(null),
                    entree.cloture().map(EntreeDeRegistre.Visa::initiales).orElse(null));
        }
    }

    /** Une inscription ajoutée ou close entre deux versions, en mots. */
    public record VueChangementDInscription(String inscription, String section, int numero, String nature,
                                            String natureEnClair) {

        static VueChangementDInscription de(ComparaisonDeVersions.ChangementDInscription changement) {
            return new VueChangementDInscription(changement.inscription().toString(), changement.section(),
                    changement.numero(), changement.nature().name(), changement.nature().enClair());
        }
    }
}
