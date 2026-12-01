package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Une version de l'horaire type d'un intervenant : ses quarts par jour de la semaine, leurs pauses, et
 * les secteurs qu'il dessert, à compter d'une date d'effet (critère 5.1 du Devis, ADR-0033).
 *
 * <p><strong>Datée et sans rétroactivité.</strong> Un horaire ne se réécrit pas : le changer, c'est en
 * inscrire une nouvelle version qui s'applique à compter d'aujourd'hui ou plus tard, au calendrier de
 * l'établissement. Ce qui a été planifié sur l'ancien horaire reste explicable par lui. Deux versions de
 * même date d'effet se départagent par leur numéro : la plus récente corrige l'autre avant qu'elle ne
 * s'applique.
 *
 * <p>Les <strong>secteurs</strong> sont des codes de territoires de l'établissement (ADR-0024) : on
 * réutilise le découpage qui sert déjà aux rattachements des usagers et aux charges de cas, plutôt que
 * d'en inventer un second. Aucun secteur n'est valide : l'intervenant dessert alors le territoire de son
 * port d'attache, que l'horaire n'a pas à recopier.
 */
public record HoraireType(UUID identifiant, IdentifiantEtablissement etablissement, String intervenant, int version,
                          LocalDate dateEffet, List<Quart> quarts, List<String> secteurs, String auteur,
                          Instant consigneA) {

    public HoraireType {
        if (identifiant == null || etablissement == null || auteur == null || auteur.isBlank() || consigneA == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.horaire-type-appartient-etablissement-nomme-son",
                    "Un horaire type appartient à un établissement, et nomme son auteur et sa date.");
        }
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.horaire.horaire-type-nomme-son-intervenant",
                    "Un horaire type nomme son intervenant.");
        }
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.horaire.versions-horaire-numerotent-partir-1",
                    "Les versions d'un horaire se numérotent à partir de 1.");
        }
        if (dateEffet == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.horaire-type-applique-compter-date-effet",
                    "Un horaire type s'applique à compter d'une date d'effet.");
        }
        intervenant = intervenant.strip();
        quarts = quarts == null ? List.of()
                : quarts.stream().sorted(Comparator.comparingInt(Quart::debutDansLaSemaine)).toList();
        secteurs = secteurs == null ? List.of()
                : secteurs.stream().filter(code -> code != null && !code.isBlank())
                        .map(code -> code.strip().toUpperCase(Locale.ROOT)).distinct().sorted().toList();
        exigerDesQuartsDisjoints(quarts);
    }

    /**
     * Une nouvelle version, refusée si elle remonte avant aujourd'hui : un horaire passé a servi à
     * planifier, et le réécrire ferait mentir ce qui en a découlé.
     */
    public static HoraireType etablir(UUID identifiant, IdentifiantEtablissement etablissement, String intervenant,
                                      int version, LocalDate dateEffet, List<Quart> quarts, List<String> secteurs,
                                      Acte acte) {
        if (dateEffet != null && dateEffet.isBefore(acte.aujourdHui())) {
            throw new RegleMetierViolee("refus.domaine.horaire.horaire-applique-retroactivement-date-effet-aujourd-hui",
                    "Un horaire ne s'applique pas rétroactivement : la date d'effet est aujourd'hui ({{acte}}) ou plus tard.",
                    ParametreDeRefus.texte("acte", String.valueOf(acte.aujourdHui())));
        }
        return new HoraireType(identifiant, etablissement, intervenant, version, dateEffet, quarts, secteurs,
                acte.auteur(), acte.le());
    }

    /** Qui inscrit la version, quand, et quel jour on est chez l'établissement. */
    public record Acte(String auteur, Instant le, LocalDate aujourdHui) {
    }

    /** Les quarts qui commencent ce jour de la semaine. */
    public List<Quart> quartsDu(DayOfWeek jour) {
        return quarts.stream().filter(quart -> quart.jour().equals(jour)).toList();
    }

    /** La version qui s'applique à cette date : la dernière date d'effet atteinte, puis le plus grand numéro. */
    public static Optional<HoraireType> enVigueurLe(List<HoraireType> versions, LocalDate date) {
        return versions.stream().filter(version -> !version.dateEffet().isAfter(date))
                .max(Comparator.comparing(HoraireType::dateEffet).thenComparingInt(HoraireType::version));
    }

    /**
     * Deux quarts d'une même semaine ne se chevauchent pas — y compris le quart de dimanche soir qui
     * déborde sur le lundi suivant.
     */
    private static void exigerDesQuartsDisjoints(List<Quart> quarts) {
        int semaine = 7 * 24 * 60 * 60;
        for (int i = 0; i < quarts.size(); i++) {
            for (int j = i + 1; j < quarts.size(); j++) {
                Quart premier = quarts.get(i);
                Quart second = quarts.get(j);
                boolean chevauchent = second.debutDansLaSemaine() < premier.finDansLaSemaine()
                        || premier.debutDansLaSemaine() + semaine < second.finDansLaSemaine();
                if (chevauchent) {
                    throw new RegleMetierViolee("refus.domaine.horaire.deux-quarts-chevauchent-celui-celui",
                            "Deux quarts se chevauchent : celui du {{premier}} à {{premier2}} et celui du {{second}} à {{second2}}.",
                            ParametreDeRefus.texte("premier", String.valueOf(premier.libelleDuJour())),
                            ParametreDeRefus.texte("premier2", String.valueOf(premier.plage().debut())),
                            ParametreDeRefus.texte("second", String.valueOf(second.libelleDuJour())),
                            ParametreDeRefus.texte("second2", String.valueOf(second.plage().debut())));
                }
            }
        }
    }
}
