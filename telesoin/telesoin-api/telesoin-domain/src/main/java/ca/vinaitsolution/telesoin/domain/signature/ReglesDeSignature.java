package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Les versions publiées de la règle d'un type de document dans un établissement (ADR-0041), de la
 * première à la dernière.
 *
 * <p>La règle en vigueur un jour donné est celle dont la date d'entrée en vigueur est la plus récente
 * sans dépasser ce jour; à date égale, la dernière publiée l'emporte. Une version ne prend jamais effet
 * avant le jour de sa publication : un document signé hier l'a été sous la règle d'hier, et une
 * publication ne doit pas changer après coup ce qu'on attendait de lui.
 */
public final class ReglesDeSignature {

    private static final Comparator<RegleDeSignature> PAR_ENTREE_EN_VIGUEUR =
            Comparator.comparing(RegleDeSignature::enVigueurLe).thenComparingInt(RegleDeSignature::version);

    private final IdentifiantEtablissement etablissement;
    private final TypeDeDocument type;
    private final List<RegleDeSignature> versions;

    private ReglesDeSignature(IdentifiantEtablissement etablissement, TypeDeDocument type,
                              List<RegleDeSignature> versions) {
        this.etablissement = Objects.requireNonNull(etablissement, "établissement");
        this.type = Objects.requireNonNull(type, "type de document");
        this.versions = versions.stream().sorted(Comparator.comparingInt(RegleDeSignature::version)).toList();
        if (this.versions.stream().anyMatch(version -> !version.type().equals(type)
                || !version.etablissement().equals(etablissement))) {
            throw new RegleMetierViolee("Les versions d'une règle portent toutes le même type et le même établissement.");
        }
    }

    public static ReglesDeSignature de(IdentifiantEtablissement etablissement, TypeDeDocument type,
                                       List<RegleDeSignature> versions) {
        return new ReglesDeSignature(etablissement, type, Objects.requireNonNullElse(versions, List.of()));
    }

    public List<RegleDeSignature> versions() {
        return versions;
    }

    /** La version qui s'applique ce jour-là, s'il y en a une. */
    public Optional<RegleDeSignature> enVigueurLe(LocalDate jour) {
        return versions.stream().filter(version -> !version.enVigueurLe().isAfter(jour)).max(PAR_ENTREE_EN_VIGUEUR);
    }

    /** Ce que la règle exige ce jour-là; sans règle, rien n'est exigé. */
    public ExigencesDeSignature exigencesLe(LocalDate jour) {
        return enVigueurLe(jour).map(RegleDeSignature::exigences).orElse(ExigencesDeSignature.AUCUNE);
    }

    /** Publie une nouvelle version, au rang suivant; elle ne prend pas effet avant aujourd'hui. */
    public RegleDeSignature publier(UUID identifiant, LocalDate enVigueurLe, ExigencesDeSignature exigences,
                                    RegleDeSignature.Publication publication, LocalDate aujourdHui) {
        if (enVigueurLe == null || enVigueurLe.isBefore(aujourdHui)) {
            throw new RegleMetierViolee("Une règle ne s'applique pas rétroactivement : choisissez aujourd'hui ou "
                    + "une date à venir.");
        }
        return new RegleDeSignature(identifiant, etablissement, type, versions.size() + 1, enVigueurLe, exigences,
                publication);
    }
}
