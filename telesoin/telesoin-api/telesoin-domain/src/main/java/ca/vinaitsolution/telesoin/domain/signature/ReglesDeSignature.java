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
 * Les versions publiées de la règle d'un type de document — et d'une de ses déclinaisons, ou de tout le type —
 * dans un établissement (ADR-0041, ADR-0173), de la première à la dernière.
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
    private final Declinaison declinaison;
    private final List<RegleDeSignature> versions;

    private ReglesDeSignature(IdentifiantEtablissement etablissement, TypeDeDocument type, Declinaison declinaison,
                              List<RegleDeSignature> versions) {
        this.etablissement = Objects.requireNonNull(etablissement, "établissement");
        this.type = Objects.requireNonNull(type, "type de document");
        this.declinaison = Objects.requireNonNull(declinaison, "déclinaison");
        this.versions = versions.stream().sorted(Comparator.comparingInt(RegleDeSignature::version)).toList();
        if (this.versions.stream().anyMatch(version -> !version.type().equals(type)
                || !version.etablissement().equals(etablissement) || !version.declinaison().equals(declinaison))) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.versions-melangees",
                    "Les versions d'une règle portent toutes le même type, la même déclinaison et le même établissement.");
        }
    }

    public static ReglesDeSignature de(IdentifiantEtablissement etablissement, TypeDeDocument type,
                                       List<RegleDeSignature> versions) {
        return de(etablissement, type, Declinaison.GENERALE, versions);
    }

    public static ReglesDeSignature de(IdentifiantEtablissement etablissement, TypeDeDocument type,
                                       Declinaison declinaison, List<RegleDeSignature> versions) {
        return new ReglesDeSignature(etablissement, type, declinaison, Objects.requireNonNullElse(versions, List.of()));
    }

    /**
     * La règle qui s'applique ce jour-là à un document de cette déclinaison (ADR-0173) : la règle propre à la
     * déclinaison si une version en est en vigueur, sinon la règle de tout le type. Une règle propre dont la première
     * version n'est pas encore en vigueur laisse donc s'appliquer la règle générale jusqu'à sa date.
     */
    public static Optional<RegleDeSignature> applicable(ReglesDeSignature propres, ReglesDeSignature generales,
                                                        LocalDate jour) {
        return propres.enVigueurLe(jour).or(() -> generales.enVigueurLe(jour));
    }

    public Declinaison declinaison() {
        return declinaison;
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
            throw new RegleMetierViolee("refus.domaine.signature.regle-applique-retroactivement-choisissez-aujourd-hui-date",
                    "Une règle ne s'applique pas rétroactivement : choisissez aujourd'hui ou "
                    + "une date à venir.");
        }
        return new RegleDeSignature(identifiant, etablissement, type, declinaison, versions.size() + 1, enVigueurLe,
                exigences, publication);
    }
}
