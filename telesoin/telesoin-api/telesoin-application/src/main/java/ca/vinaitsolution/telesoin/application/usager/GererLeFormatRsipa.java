package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EcritureDesDatesRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EncodageRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.SeparateurRsipa;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le format d'import des évaluations du RSIPA de l'établissement (addenda 1, Q13; ADR-0177) : le lire, avec ses
 * versions, et en décrire une nouvelle sans livraison. Le format réel de l'export n'étant pas public, le gabarit
 * d'hypothèse livré vaut tant qu'aucune version n'est décrite (⛔ à confirmer avec l'organisme).
 *
 * <p>Sous la permission de l'import, {@value #IMPORTER}, en refus par défaut : ceux qui importent sont ceux qui
 * décrivent ce qu'ils importent.
 */
public class GererLeFormatRsipa {

    static final String IMPORTER = "usager.rsipa.importer";

    private final DepotFormatsRsipa formats;
    private final CalendrierDesEtablissements calendrier;

    public GererLeFormatRsipa(DepotFormatsRsipa formats, CalendrierDesEtablissements calendrier) {
        this.formats = formats;
        this.calendrier = calendrier;
    }

    /** Une version nouvelle du format; une colonne laissée vide n'est pas lue. */
    public record CommandeFormat(EncodageRsipa encodage, SeparateurRsipa separateur, EcritureDesDatesRsipa dates,
                                 String systemeSource, Map<ChampRsipa, String> colonnes, String motif) {
    }

    /** Une version du format, telle que l'écran la montre. */
    public record VueVersion(int version, boolean gabarit, EncodageRsipa encodage, SeparateurRsipa separateur,
                             EcritureDesDatesRsipa dates, String systemeSource, Map<ChampRsipa, String> colonnes,
                             String motif, String declarePar, Instant declareLe) {
    }

    /** Un renseignement que le format peut lire, et s'il est obligatoire. */
    public record VueChamp(ChampRsipa champ, boolean obligatoire) {
    }

    /**
     * @param enVigueur la version qui lit les fichiers
     * @param versions  les versions décrites, la plus récente d'abord
     * @param champs    les renseignements qu'un format peut lire
     */
    public record VueFormatRsipa(VueVersion enVigueur, List<VueVersion> versions, List<VueChamp> champs) {
    }

    @Journalise(ActeJournalise.CONSULTER_LE_FORMAT_RSIPA)
    public VueFormatRsipa consulter(ContexteAutorisation contexte) {
        exigerLaPermission(contexte);
        return vue(formats.versions(contexte));
    }

    @Journalise(ActeJournalise.DECRIRE_LE_FORMAT_RSIPA)
    public VueFormatRsipa decrire(ContexteAutorisation contexte, CommandeFormat commande) {
        exigerLaPermission(contexte);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.usager.decrivez-le-format-rsipa",
                    "Décrivez le format : encodage, séparateur, écriture des jours, colonnes et motif.");
        }
        List<FormatDImportRsipa> versions = formats.versions(contexte);
        formats.declarer(contexte, new FormatDImportRsipa(FormatDImportRsipa.prochaineVersion(versions),
                new FormatDImportRsipa.Structure(commande.encodage(), commande.separateur(), commande.dates(),
                        commande.systemeSource()), commande.colonnes(), Optional.of(new FormatDImportRsipa.Declaration(
                commande.motif(), contexte.identifiantUtilisateur(),
                calendrier.horlogeDe(contexte.etablissement()).instant()))));
        return vue(formats.versions(contexte));
    }

    static void exigerLaPermission(ContexteAutorisation contexte) {
        contexte.exigerPermission(IMPORTER, Role.ROLE_TS_INSCRIPTION);
    }

    private static VueFormatRsipa vue(List<FormatDImportRsipa> versions) {
        return new VueFormatRsipa(vue(FormatDImportRsipa.enVigueur(versions)),
                versions.reversed().stream().map(GererLeFormatRsipa::vue).toList(),
                Arrays.stream(ChampRsipa.values()).map(champ -> new VueChamp(champ, champ.estObligatoire())).toList());
    }

    private static VueVersion vue(FormatDImportRsipa format) {
        FormatDImportRsipa.Structure structure = format.structure();
        Optional<FormatDImportRsipa.Declaration> declaration = format.declaration();
        return new VueVersion(format.version(), format.estLeGabarit(), structure.encodage(), structure.separateur(),
                structure.dates(), structure.systemeSource(), format.colonnes(),
                declaration.map(FormatDImportRsipa.Declaration::motif).orElse(null),
                declaration.map(FormatDImportRsipa.Declaration::par).orElse(null),
                declaration.map(FormatDImportRsipa.Declaration::le).orElse(null));
    }
}
