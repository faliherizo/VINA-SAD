package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.LotRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface.Traitement;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * La réception depuis I-CLSC (critères 19.8 et 3.1, ADR-0112) : les lots TSI1 déposés par I-CLSC sont lus, consignés
 * chiffrés au journal d'interface (flux {@code iclsc-entrant}), et chacun de leurs faits est rapproché de l'usager par
 * son identifiant I-CLSC — ou, pour un identifiant reçu, par le NAM — puis proposé à l'équipe. Rien n'est appliqué
 * d'office : I-CLSC reste le système source.
 *
 * <p>Idempotent : un lot déjà reçu sous le même numéro est un doublon, sans retraitement; un fait déjà connu n'est pas
 * proposé deux fois. Rejouable : un lot dont des faits attendent leur usager reste en erreur, et sa reprise propose
 * ceux qui se rapprochent désormais.
 */
public class RecevoirDICLSC implements SuivreLesInterfaces.RepriseSortante {

    /** Le flux entrant des lots d'I-CLSC, au journal d'interface. */
    public static final String FLUX = "iclsc-entrant";
    static final String SOURCE = "ICLSC";
    static final String TYPE = "ICLSC^LOT";

    private final Entrees entrees;
    private final Registres registres;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** D'où viennent les lots, où ils se consignent, comment leur contenu se chiffre, et la transaction. */
    public record Entrees(SourceDeFichiers source, DepotMessagesDInterface journal, ChiffrementDesDonnees chiffrement,
                          TransactionUnique transaction) {
    }

    /** Les faits proposés, les fiches et le registre, et les systèmes sources de l'établissement. */
    public record Registres(DepotFaitsICLSC faits, DepotFichesUsager fiches, DepotUsagers usagers,
                            Function<IdentifiantEtablissement, List<ValeurDeReferentiel>> systemes) {
    }

    /** Ce qu'un passage a fait : les lots lus, et les faits proposés à l'équipe. */
    public record Bilan(int lots, int faits) {
    }

    public RecevoirDICLSC(Entrees entrees, Registres registres, Clock horloge, Supplier<UUID> identifiants) {
        this.entrees = entrees;
        this.registres = registres;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /**
     * Un passage pour un établissement : chaque fichier déposé est lu, consigné, puis classé.
     *
     * <p>Le dépôt est commun à tous les établissements de la plateforme : le lot qui en nomme un autre est laissé en
     * place pour lui. Le prendre le lui ferait perdre, et verserait ses renseignements au journal d'un tiers. Un lot
     * dont le destinataire est inconnu de la plateforme, ou illisible, est pris, pour que son rejet se voie.
     *
     * @param connus tous les établissements de la plateforme, même suspendus : leur lot les attend
     */
    public Bilan executer(IdentifiantEtablissement etablissement, Set<IdentifiantEtablissement> connus) {
        ContexteAutorisation contexte = ContexteAutorisation.systeme(etablissement);
        int lots = 0;
        int faits = 0;
        for (String nom : entrees.source().aRecevoir()) {
            byte[] contenu = entrees.source().lire(nom);
            if (attendAutrui(contenu, etablissement, connus)) {
                continue;
            }
            faits += recevoir(contexte, nom, contenu);
            entrees.source().classer(nom);
            lots++;
        }
        return new Bilan(lots, faits);
    }

    private static boolean attendAutrui(byte[] contenu, IdentifiantEtablissement etablissement,
                                        Set<IdentifiantEtablissement> connus) {
        return LotRecuDICLSC.destinataire(contenu).filter(code -> !code.equals(etablissement.code()))
                .filter(code -> connus.stream().anyMatch(connu -> connu.code().equals(code))).isPresent();
    }

    /** Relit un lot tel qu'il a été consigné, et propose ce qui se rapproche désormais. */
    @Override
    public MessageDInterface reprendre(MessageDInterface lot, String par) {
        ContexteAutorisation contexte = ContexteAutorisation.systeme(lot.etablissement());
        byte[] contenu = entrees.chiffrement().dechiffrer(lot.etablissement(),
                entrees.journal().contenu(contexte, lot.identifiant()));
        MessageDInterface repris = entrees.transaction().executer(() -> {
            Issue issue = traiter(contexte, contenu, lot.identifiant(), lot.recuLe());
            MessageDInterface suite = lot.reprendre(issue.traitement(par, horloge.instant()));
            entrees.journal().ajouter(suite);
            return suite;
        });
        return repris;
    }

    private int recevoir(ContexteAutorisation contexte, String nom, byte[] contenu) {
        Instant recu = horloge.instant();
        String numero = numero(nom, contenu);
        String empreinte = MoteurHl7.empreinte(new String(contenu, StandardCharsets.UTF_8));
        Optional<MessageDInterface> deja = entrees.journal().parProvenance(contexte, FLUX, SOURCE, numero);
        if (deja.isPresent()) {
            entrees.journal().ajouter(deja.get().doublon(deja.get().empreinte().equals(empreinte)
                    ? "Même lot déjà reçu : non retraité." : "Numéro de lot déjà reçu pour un autre contenu : refusé.",
                    MoteurHl7.SYSTEME, recu));
            return 0;
        }
        UUID identifiant = identifiants.get();
        return entrees.transaction().executer(() -> {
            Issue issue = traiter(contexte, contenu, identifiant, recu);
            entrees.journal().consigner(new MessageDInterface(identifiant, contexte.etablissement(), FLUX,
                    DirectionDeMessage.ENTRANT, new MessageDInterface.Provenance(SOURCE, TYPE, numero, LotRecuDICLSC.FORMAT,
                    issue.genereLe()), recu, empreinte, List.of(issue.traitement(MoteurHl7.SYSTEME, recu))),
                    entrees.chiffrement().chiffrer(contexte.etablissement(), contenu));
            return issue.proposes();
        });
    }

    /** Ce que la lecture d'un lot a produit : les faits proposés, et ce qui reste à reprendre. */
    private record Issue(Optional<Instant> genereLe, int proposes, int connus, int sansUsager,
                         List<LotRecuDICLSC.LigneRefusee> refusees, Optional<RefusHl7> rejet) {

        Traitement traitement(String par, Instant le) {
            if (rejet.isPresent()) {
                return Traitement.refuse(rejet.get(), par, le);
            }
            String bilan = proposes + " fait(s) proposé(s) à l'équipe, " + connus + " déjà connu(s)";
            if (sansUsager == 0 && refusees.isEmpty()) {
                return Traitement.traite(bilan + ".", par, le);
            }
            String lignes = refusees.stream().limit(5).map(ligne -> "ligne " + ligne.ligne() + " : " + ligne.motif())
                    .reduce((premiere, suivante) -> premiere + "; " + suivante).map(texte -> " Refusées : " + texte)
                    .orElse("");
            return Traitement.refuse(RefusHl7.erreur(CodeDErreurHl7.IDENTIFIANT_INCONNU, "FA", bilan + "; "
                    + sansUsager + " sans usager rapproché (portez l'identifiant I-CLSC à la fiche, puis reprenez le "
                    + "lot)." + lignes), par, le);
        }
    }

    private Issue traiter(ContexteAutorisation contexte, byte[] contenu, UUID lot, Instant recu) {
        LotRecuDICLSC lu;
        try {
            lu = LotRecuDICLSC.lire(contenu);
        } catch (RefusHl7 illisible) {
            return new Issue(Optional.empty(), 0, 0, 0, List.of(), Optional.of(illisible));
        }
        if (!lu.etablissement().equals(contexte.etablissement().code())) {
            return new Issue(Optional.of(lu.genereLe()), 0, 0, 0, List.of(), Optional.of(RefusHl7.rejet(
                    CodeDErreurHl7.ERREUR_INTERNE, "EN", "Le lot est destiné à un autre établissement.")));
        }
        Optional<ValeurDeReferentiel> systeme = systemeICLSC(contexte);
        int proposes = 0;
        int connus = 0;
        int sansUsager = 0;
        for (FaitRecuDICLSC fait : lu.faits()) {
            Optional<IdentifiantUsager> usager = systeme.flatMap(iclsc -> usager(contexte, iclsc, fait));
            if (usager.isEmpty()) {
                sansUsager++;
            } else if (registres.faits().proposer(new FaitICLSCPropose(identifiants.get(), contexte.etablissement(),
                    usager.get(), fait, lot, recu, Optional.empty()))) {
                proposes++;
            } else {
                connus++;
            }
        }
        return new Issue(Optional.of(lu.genereLe()), proposes, connus, sansUsager, lu.refusees(), Optional.empty());
    }

    /** L'usager du fait : celui qui porte l'identifiant I-CLSC, ou, pour un identifiant reçu, celui du NAM. */
    private Optional<IdentifiantUsager> usager(ContexteAutorisation contexte, ValeurDeReferentiel iclsc,
                                              FaitRecuDICLSC fait) {
        if (fait.nature() == FaitRecuDICLSC.Nature.IDENTIFIANT) {
            return registres.usagers().parNam(contexte, new NumeroAssuranceMaladie(fait.detail()))
                    .map(Usager::identifiant);
        }
        return registres.fiches().porteurDeLIdentifiant(contexte,
                new IdentifiantSource(iclsc.id(), fait.identifiantICLSC()));
    }

    Optional<ValeurDeReferentiel> systemeICLSC(ContexteAutorisation contexte) {
        return registres.systemes().apply(contexte.etablissement()).stream().filter(ValeurDeReferentiel::active)
                .filter(valeur -> SOURCE.equals(valeur.code()) || SOURCE.equals(valeur.codeExterne())).findFirst();
    }

    /** Le numéro de l'en-tête, sinon le nom du fichier : un lot illisible se consigne et se suit lui aussi. */
    private static String numero(String nom, byte[] contenu) {
        String premiere = new String(contenu, StandardCharsets.UTF_8).lines().findFirst().orElse("");
        String[] entete = premiere.split("\\|", -1);
        String numero = entete.length > 3 && "EN".equals(entete[0]) ? entete[3].strip() : "";
        String retenu = numero.isEmpty() ? nom.replaceFirst("\\.tsi$", "") : numero;
        return retenu.length() > 199 ? retenu.substring(0, 199) : retenu;
    }
}
