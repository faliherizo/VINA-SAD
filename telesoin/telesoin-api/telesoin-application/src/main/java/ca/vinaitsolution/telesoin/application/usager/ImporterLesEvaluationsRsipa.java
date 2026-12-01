package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.CandidatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FichierRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.LectureDuFichierRsipa;
import ca.vinaitsolution.telesoin.domain.usager.LigneRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RapportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les évaluations du RSIPA lues d'un fichier CSV et versées aux dossiers (addenda 1, Q13; critères 4.4 et 3.2;
 * ADR-0177). L'OEMC et le profil ISO-SMAF restent saisis et calculés au RSIPA : la solution lit son export, pour
 * éviter la double saisie, et n'y recalcule rien.
 *
 * <p>Deux gestes, sur le même fichier : l'<em>essai à blanc</em> rend le compte rendu ligne par ligne sans rien
 * écrire; le <em>versement</em> le refait et verse, en ajout seul et avec leur provenance, les lignes sûres et les
 * lignes ambiguës qu'une personne a tranchées. Le fichier n'est jamais conservé.
 */
public class ImporterLesEvaluationsRsipa {

    private final DepotFormatsRsipa formats;
    private final DepotEvaluationsRsipa evaluations;
    private final RepertoireRsipaDesUsagers repertoire;
    private final CalendrierDesEtablissements calendrier;
    private final Supplier<UUID> identifiants;

    /** Les ports de l'import. */
    public record Sources(DepotFormatsRsipa formats, DepotEvaluationsRsipa evaluations,
                          RepertoireRsipaDesUsagers repertoire) {
    }

    /** Le calendrier et les identifiants sont injectés pour des essais déterministes. */
    public ImporterLesEvaluationsRsipa(Sources sources, CalendrierDesEtablissements calendrier,
                                       Supplier<UUID> identifiants) {
        this.formats = sources.formats();
        this.evaluations = sources.evaluations();
        this.repertoire = sources.repertoire();
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /** Le fichier choisi : son nom et ses octets, reçus en base64. */
    public record CommandeFichier(String nom, byte[] contenu) {
    }

    /** L'usager qu'une personne désigne pour une ligne ambiguë. */
    public record DecisionRsipa(int ligne, UUID usager) {
    }

    /** Le même fichier, et les décisions prises sur ses lignes ambiguës. */
    public record CommandeVersement(String nom, byte[] contenu, List<DecisionRsipa> decisions) {
    }

    @Journalise(ActeJournalise.ESSAYER_UN_IMPORT_RSIPA)
    public RapportDImportRsipa essayer(ContexteAutorisation contexte, CommandeFichier commande) {
        GererLeFormatRsipa.exigerLaPermission(contexte);
        Lecture lecture = lire(contexte, commande == null ? null : new FichierRecu(commande.nom(), commande.contenu()));
        return RapportDImportRsipa.de(lecture.fichier(), lecture.format(), lecture.rapport(), Set.of());
    }

    @Journalise(ActeJournalise.VERSER_UN_IMPORT_RSIPA)
    public RapportDImportRsipa verser(ContexteAutorisation contexte, CommandeVersement commande) {
        GererLeFormatRsipa.exigerLaPermission(contexte);
        Lecture lecture = lire(contexte, commande == null ? null : new FichierRecu(commande.nom(), commande.contenu()));
        List<RapportRsipa.AVerser> aVerser = lecture.rapport().aVerser(decisions(commande.decisions()));
        Instant maintenant = calendrier.horlogeDe(contexte.etablissement()).instant();
        Set<String> versees = evaluations.verser(aVerser.stream().map(ligne -> evaluation(contexte, lecture, ligne,
                maintenant)).toList());
        return RapportDImportRsipa.de(lecture.fichier(), lecture.format(), lecture.rapport(), versees);
    }

    private record FichierRecu(String nom, byte[] contenu) {
    }

    private record Lecture(FichierRsipa fichier, FormatDImportRsipa format, RapportRsipa rapport) {
    }

    private Lecture lire(ContexteAutorisation contexte, FichierRecu recu) {
        if (recu == null) {
            throw new RegleMetierViolee("refus.application.usager.choisissez-un-fichier-rsipa",
                    "Choisissez le fichier exporté du RSIPA.");
        }
        FichierRsipa fichier = new FichierRsipa(recu.nom(), recu.contenu());
        FormatDImportRsipa format = FormatDImportRsipa.enVigueur(formats.versions(contexte));
        List<LigneRsipa> lues = LectureDuFichierRsipa.lire(fichier, format,
                calendrier.aujourdHui(contexte.etablissement()));
        CandidatsRsipa candidats = new CandidatsRsipa(repertoire.parNams(contexte, RapportRsipa.nams(lues)),
                repertoire.parIdentifiantsSources(contexte, format.structure().systemeSource(),
                        RapportRsipa.identifiantsSources(lues)));
        return new Lecture(fichier, format, RapportRsipa.etablir(lues, candidats,
                evaluations.dejaVersees(contexte, RapportRsipa.empreintes(lues))));
    }

    private static Map<Integer, IdentifiantUsager> decisions(List<DecisionRsipa> decisions) {
        Map<Integer, IdentifiantUsager> parLigne = new HashMap<>();
        for (DecisionRsipa decision : decisions == null ? List.<DecisionRsipa>of() : decisions) {
            if (decision.usager() == null || parLigne.put(decision.ligne(),
                    new IdentifiantUsager(decision.usager())) != null) {
                throw new RegleMetierViolee("refus.application.usager.une-decision-par-ligne-rsipa",
                        "Désignez un seul usager pour la ligne {{ligne}}.",
                        ParametreDeRefus.nombre("ligne", decision.ligne()));
            }
        }
        return parLigne;
    }

    private EvaluationRsipa evaluation(ContexteAutorisation contexte, Lecture lecture, RapportRsipa.AVerser ligne,
                                       Instant maintenant) {
        return new EvaluationRsipa(identifiants.get(), ligne.usager(), contexte.etablissement(),
                ligne.evaluation().contenu(), new EvaluationRsipa.Provenance(new EvaluationRsipa.Origine(
                lecture.fichier().nom(), lecture.fichier().empreinte(), ligne.numero(), lecture.format().version()),
                ligne.evaluation().empreinte(), contexte.identifiantUtilisateur(), maintenant));
    }
}
