package ca.vinaitsolution.telesoin.domain.rapport;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Les versions de cibles d'un établissement (ADR-0175), lues à un jour.
 *
 * <p>Versionnées en ajout seul : pour un indicateur et une portée, la version en vigueur un jour est, parmi celles
 * dont la validité couvre ce jour, la plus récemment déclarée. Les autres restent à l'historique, remplacées ce
 * jour-là — rien n'est effacé, et l'on peut toujours dire quelle cible valait à une date passée.
 */
public final class CiblesDeLEtablissement {

    /** L'état d'une version un jour donné. */
    public enum Etat {
        EN_VIGUEUR,
        A_VENIR,
        REMPLACEE,
        ECHUE
    }

    private static final Comparator<CibleDIndicateur> PLUS_RECENTE_D_ABORD = Comparator
            .comparing((CibleDIndicateur cible) -> cible.declaration().le())
            .thenComparing(CibleDIndicateur::identifiant).reversed();

    private final List<CibleDIndicateur> versions;

    private CiblesDeLEtablissement(List<CibleDIndicateur> versions) {
        this.versions = versions.stream().sorted(PLUS_RECENTE_D_ABORD).toList();
    }

    public static CiblesDeLEtablissement de(List<CibleDIndicateur> versions) {
        return new CiblesDeLEtablissement(versions == null ? List.of() : versions);
    }

    /** Toutes les versions, la plus récemment déclarée d'abord. */
    public List<CibleDIndicateur> versions() {
        return versions;
    }

    /** La version en vigueur ce jour pour cet indicateur et cette portée, s'il y en a une — fixée ou à fixer. */
    public Optional<CibleDIndicateur> enVigueur(IndicateurCible indicateur, PorteeDeCible portee, LocalDate jour) {
        return versions.stream()
                .filter(cible -> cible.vise(indicateur, portee) && cible.validite().couvre(jour))
                .findFirst();
    }

    /** L'état d'une version ce jour : en vigueur, à venir, remplacée par une plus récente, ou échue. */
    public Etat etat(CibleDIndicateur version, LocalDate jour) {
        if (version.validite().du().isAfter(jour)) {
            return Etat.A_VENIR;
        }
        if (!version.validite().couvre(jour)) {
            return Etat.ECHUE;
        }
        boolean enVigueur = enVigueur(version.indicateur(), version.portee(), jour)
                .filter(version::equals).isPresent();
        return enVigueur ? Etat.EN_VIGUEUR : Etat.REMPLACEE;
    }
}
