package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Les réglages d'archivage d'un établissement (critère 3.8, ADR-0138) : combien de temps l'archive d'un dossier se
 * conserve, et où elle va. Ce sont des paramètres du module « conservation », fixés par l'établissement à l'écran
 * Paramètres; la plateforme n'invente aucune durée.
 *
 * <p>Défaut documenté : rien n'est déclaré — durée nulle, lieu {@value #LIEU_NON_DECLARE} — et tout archivage est
 * refusé tant que l'établissement n'a pas dit l'un et l'autre (une règle « archiver » ne se consigne pas, une
 * archive approuvée échoue au rapport, le dossier reste tel quel).
 *
 * @param mois        durée de conservation de l'archive en mois, si elle est déclarée
 * @param permanente  vrai si l'archive se conserve en permanence
 * @param lieu        destination de conservation du paquet, si elle est déclarée
 * @param destination le conteneur dédié, ou à qui le paquet est remis
 */
public record ReglesDArchivage(Optional<Integer> mois, boolean permanente, Optional<LieuDArchivage> lieu,
                               Optional<String> destination) {

    public static final String PARAMETRE_DUREE = "archivageDureeMois";
    public static final String PARAMETRE_PERMANENTE = "archivageConservationPermanente";
    public static final String PARAMETRE_LIEU = "archivageLieu";
    public static final String PARAMETRE_DESTINATION = "archivageDestination";
    public static final String LIEU_NON_DECLARE = "NON_DECLARE";

    public ReglesDArchivage {
        if (mois == null || lieu == null || destination == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.archivage-reglages",
                    "Les réglages d'archivage disent leur durée, leur lieu et leur destination, même absents.");
        }
        mois = mois.filter(nombre -> nombre > 0);
        destination = destination.map(String::strip).filter(texte -> !texte.isEmpty());
    }

    /** Le défaut : rien n'est déclaré. */
    public static ReglesDArchivage nonDeclarees() {
        return new ReglesDArchivage(Optional.empty(), false, Optional.empty(), Optional.empty());
    }

    /** Lus dans les paramètres en vigueur de l'établissement, sous leur forme canonique. */
    public static ReglesDArchivage depuis(Function<String, Optional<String>> parametre) {
        return new ReglesDArchivage(parametre.apply(PARAMETRE_DUREE).map(Integer::valueOf),
                parametre.apply(PARAMETRE_PERMANENTE).map(Boolean::parseBoolean).orElse(false),
                parametre.apply(PARAMETRE_LIEU).filter(code -> !LIEU_NON_DECLARE.equals(code))
                        .map(LieuDArchivage::valueOf),
                parametre.apply(PARAMETRE_DESTINATION));
    }

    /** Les valeurs du paramètre {@link #PARAMETRE_LIEU}, défaut en tête. */
    public static String[] choixDeLieu() {
        return Stream.concat(Stream.of(LIEU_NON_DECLARE), Arrays.stream(LieuDArchivage.values()).map(Enum::name))
                .toArray(String[]::new);
    }

    /** Ce qui manque pour archiver, en clair; vide si l'archivage est admis. */
    public List<String> manques() {
        List<String> manques = new ArrayList<>();
        if (mois.isPresent() && permanente) {
            manques.add("une durée en mois ou la conservation permanente, non les deux");
        } else if (mois.isEmpty() && !permanente) {
            manques.add("la durée de conservation de l'archive (en mois, ou permanente)");
        }
        if (lieu.isEmpty()) {
            manques.add("le lieu d'archivage");
        }
        lieu.filter(choisi -> choisi.exigeUneDestination() && destination.isEmpty())
                .ifPresent(choisi -> manques.add("la destination de « %s »".formatted(choisi.libelle())));
        lieu.filter(choisi -> !choisi.estBranche())
                .ifPresent(choisi -> manques.add("« %s » n'est pas branché à cette installation".formatted(
                        choisi.libelle())));
        return manques;
    }

    public boolean sontCompletes() {
        return manques().isEmpty();
    }

    /** La durée déclarée : en mois, permanente, ou à fixer. */
    public DureeDeConservation duree() {
        if (mois.isPresent() && !permanente) {
            return DureeDeConservation.enMois(mois.get());
        }
        return permanente && mois.isEmpty() ? DureeDeConservation.conservationPermanente()
                : DureeDeConservation.aFixer();
    }

    /** @throws RegleMetierViolee si l'archivage est exigé et qu'un réglage manque */
    public void exigerCompletes() {
        List<String> manques = manques();
        if (!manques.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.conservation.archivage-incomplet",
                    "L'archivage est exigé, mais les réglages d'archivage de l'établissement sont incomplets : "
                            + "{{manques}}. Fixez-les à l'écran Paramètres, module « conservation ».",
                    ParametreDeRefus.texte("manques", String.join("; ", manques)));
        }
    }

    /** Les conditions de l'archive scellée ce jour-là; refusé si un réglage manque. */
    public ConditionsDeLArchive conditions(LocalDate archiveLe) {
        exigerCompletes();
        DureeDeConservation duree = duree();
        return new ConditionsDeLArchive(duree, duree.echeance(archiveLe), lieu.orElseThrow(), destination);
    }
}
