package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.donnees.AttestationDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.CibleDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DestructionApprouvee;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLInstruction;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * FONC-S06, FONC-S07 (Contrat 10.23.06 a) et b)) — l'exploitation consigne les instructions de
 * destruction de l'organisme, les exécute, et en produit l'attestation.
 *
 * <p>L'exploitation, non l'établissement : c'est le fournisseur qui détruit et qui atteste. Une
 * instruction se consigne avec la personne qui l'a donnée pour l'organisme et sa date; elle ne
 * s'exécute qu'une fois, et son exécution laisse un journal d'effacement conservé 3 ans
 * (annexe 10.23.06 A), où est aussi constaté que les sessions des comptes effacés sont refusées. Au
 * terme du contrat, la destruction de l'établissement n'est possible que
 * sur un établissement clôturé, et une seule instruction de ce genre existe par établissement.
 */
public class DetruireLesDonnees {

    private final DepotEtablissements etablissements;
    private final DepotContrats contrats;
    private final PortesDeLaDestruction portes;
    private final Horodatage horodatage;

    public DetruireLesDonnees(DepotEtablissements etablissements, DepotContrats contrats,
                              PortesDeLaDestruction portes, Horodatage horodatage) {
        this.etablissements = etablissements;
        this.contrats = contrats;
        this.portes = portes;
        this.horodatage = horodatage;
    }

    @Journalise(ActeJournalise.CONSIGNER_UNE_INSTRUCTION_DE_DESTRUCTION)
    public VueInstructionDeDestruction consigner(ContexteAutorisation contexte, @EtablissementVise String code,
                                                 DemandeDInstruction demande) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement etablissement = charger(code);
        InstructionDeDestruction instruction = InstructionDeDestruction.consigner(
                new Consignation(horodatage.nouvelIdentifiant(), etablissement.identifiant(),
                        contexte.identifiantUtilisateur(), horodatage.maintenant()),
                termes(etablissement, demande), horlogeDe(etablissement));
        instruction.exigerExecutable(etablissement.etat());
        portes.registre().consigner(instruction);
        return VueInstructionDeDestruction.de(instruction, Optional.empty(), horlogeDe(etablissement));
    }

    /** Exécute l'instruction : efface, vérifie, inscrit le journal — tout, ou rien. */
    @Journalise(ActeJournalise.EXECUTER_UNE_DESTRUCTION)
    public VueInstructionDeDestruction executer(ContexteAutorisation contexte, String code, UUID identifiant) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement etablissement = charger(code);
        InstructionDeDestruction instruction = instruction(etablissement.identifiant(), identifiant);
        if (portes.registre().journal(instruction).isPresent()) {
            throw new RegleMetierViolee("refus.application.donnees.instruction-deja-ete-executee-journal-effacement-fait",
                    "Cette instruction a déjà été exécutée; son journal d'effacement en fait foi.");
        }
        instruction.exigerExecutable(etablissement.etat());
        Clock horloge = horlogeDe(etablissement);
        JournalDEffacement journal = effacer(instruction, contexte.identifiantUtilisateur(), horloge);
        effacerHorsDeLaBase(instruction, contexte.identifiantUtilisateur());
        return VueInstructionDeDestruction.de(instruction, Optional.of(journal), horloge);
    }

    /**
     * Devis 16.19 (ADR-0036) — détruit le dossier d'un usager échu au calendrier de conservation, sur
     * l'approbation de l'établissement, par le même moteur et avec les mêmes preuves qu'une instruction
     * de l'organisme : l'approbation est consignée comme instruction (portée USAGER, échéance le jour
     * même), puis exécutée, journal d'effacement compris.
     *
     * <p>Sans contexte de personne : la décision est l'approbation, déjà journalisée par le cas
     * d'utilisation qui la reçoit; la signature n'admet qu'une destruction approuvée, et seulement
     * d'un usager qu'elle vise.
     *
     * @return l'instruction consignée et son journal d'effacement
     */
    public VueInstructionDeDestruction detruireSurApprobation(DestructionApprouvee approbation, UUID usager) {
        if (!approbation.vise(usager)) {
            throw new RegleMetierViolee("refus.application.donnees.approbation-vise-destruction-usager",
                    "Cette approbation ne vise pas la destruction de cet usager.");
        }
        return detruireSurApprobation(approbation, CibleDeLaDestruction.usager(usager));
    }

    /**
     * Devis 16.19 (ADR-0091) — efface ces pièces jointes du dossier d'un usager, et elles seules, sur
     * l'approbation d'une épuration de l'établissement : l'approbation est consignée comme instruction de
     * portée PIECES_JOINTES qui nomme chaque pièce, puis exécutée par le même moteur — la base n'ouvre ses
     * verrous en ajout seul qu'aux lignes de ces pièces —, journal d'effacement compris, puis les contenus
     * de ces pièces quittent l'entrepôt.
     *
     * @return l'instruction consignée et son journal d'effacement
     */
    public VueInstructionDeDestruction detruireDesPiecesSurApprobation(DestructionApprouvee approbation, UUID usager,
                                                                       Set<UUID> pieces) {
        if (!approbation.viseDesPieces(usager)) {
            throw new RegleMetierViolee("refus.application.donnees.approbation-vise-effacement-pieces-jointes-usager",
                    "Cette approbation ne vise pas l'effacement des pièces jointes de cet usager.");
        }
        return detruireSurApprobation(approbation, CibleDeLaDestruction.piecesJointes(usager, pieces));
    }

    private VueInstructionDeDestruction detruireSurApprobation(DestructionApprouvee approbation,
                                                               CibleDeLaDestruction cible) {
        UUID usager = cible.usager().orElseThrow();
        Etablissement etablissement = etablissements.parIdentifiant(approbation.etablissement())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.etablissement-inconnu-registre",
                        "Établissement inconnu du registre."));
        if (!portes.effaceur().usagerPresent(etablissement.identifiant(), usager)) {
            throw new RessourceIntrouvable("refus.application.donnees.aucun-usager-etablissement",
                    "Aucun usager « {{usager}} » dans cet établissement.",
                    ParametreDeRefus.texte("usager", String.valueOf(usager)));
        }
        Clock horloge = horlogeDe(etablissement);
        LocalDate jour = LocalDate.ofInstant(approbation.approuveeA(), horloge.getZone());
        InstructionDeDestruction instruction = InstructionDeDestruction.consigner(
                new Consignation(horodatage.nouvelIdentifiant(), etablissement.identifiant(), approbation.approuveePar(),
                        horodatage.maintenant()),
                new TermesDeLInstruction(cible, approbation.donneePar(), jour, jour), horloge);
        portes.registre().consigner(instruction);
        JournalDEffacement journal = effacer(instruction, approbation.approuveePar(), horloge);
        effacerHorsDeLaBase(instruction, approbation.approuveePar());
        return VueInstructionDeDestruction.de(instruction, Optional.of(journal), horloge);
    }

    /**
     * Après l'effacement validé de la base, jamais avant : les contenus des pièces jointes de la cible, puis, à la fin
     * du contrat, la clé de l'établissement (ADR-0060, 0061). Détruire une clé est irréversible, et un effacement
     * refusé doit laisser l'établissement lisible.
     */
    private void effacerHorsDeLaBase(InstructionDeDestruction instruction, String executant) {
        var etablissement = instruction.consignation().etablissement();
        var cible = instruction.termes().cible();
        if (cible.toutLEtablissement()) {
            portes.hors().contenus().effacerLEtablissement(etablissement);
            portes.hors().cles().effacer(etablissement, executant);
        } else if (cible.portee() == PorteeDeLaDestruction.PIECES_JOINTES) {
            portes.hors().contenus().effacerDesPieces(etablissement, new IdentifiantUsager(cible.usager().orElseThrow()),
                    cible.pieces());
        } else {
            portes.hors().contenus().effacerLUsager(etablissement, new IdentifiantUsager(cible.usager().orElseThrow()));
        }
    }

    /** Efface, vérifie, inscrit le journal — tout, ou rien. */
    private JournalDEffacement effacer(InstructionDeDestruction instruction, String executant, Clock horloge) {
        return portes.effaceur().effacer(instruction, effacement -> {
            JournalDEffacement etabli = JournalDEffacement.etablir(instruction, executant, effacement, horloge.getZone())
                    .sessionsVerifiees(compteVisePresent(instruction));
            portes.registre().inscrire(etabli);
            return etabli;
        });
    }

    /** Toutes les instructions de tous les établissements, de la plus récente à la plus ancienne. */
    public List<VueInstructionDeDestruction> lister(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return portes.registre().toutes().stream().map(instruction -> VueInstructionDeDestruction.de(instruction,
                portes.registre().journal(instruction),
                horodatage.horlogeDe(instruction.consignation().etablissement()))).toList();
    }

    public AttestationDeDestruction attestation(ContexteAutorisation contexte, String code, UUID identifiant) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement etablissement = charger(code);
        return attester(etablissement, instruction(etablissement.identifiant(), identifiant), portes);
    }

    /**
     * Rédige l'attestation d'une instruction exécutée; partagée avec la consultation de l'établissement.
     *
     * <p>Les heures s'y lisent au fuseau inscrit au journal d'effacement, non au fuseau du moment : la
     * destruction de fin de contrat efface les paramètres de l'établissement avec le reste, et
     * l'attestation, retéléchargée ensuite, doit dire les mêmes heures que le jour de l'exécution.
     */
    static AttestationDeDestruction attester(Etablissement etablissement, InstructionDeDestruction instruction,
                                             PortesDeLaDestruction portes) {
        JournalDEffacement journal = portes.registre().journal(instruction).orElseThrow(() -> new RegleMetierViolee("refus.application.donnees.instruction-encore-executee-rien-attester",
                "Cette instruction n'est pas encore exécutée : il n'y a rien à attester."));
        return AttestationDeDestruction.de(etablissement.nom(), journal);
    }

    private TermesDeLInstruction termes(Etablissement etablissement, DemandeDInstruction demande) {
        IdentifiantEtablissement identifiant = etablissement.identifiant();
        if (demande.portee() == PorteeDeLaDestruction.ETABLISSEMENT) {
            if (portes.registre().de(identifiant).stream().anyMatch(dejaLa -> dejaLa.termes().cible().toutLEtablissement())) {
                throw new RegleMetierViolee("refus.application.donnees.destruction-fin-contrat-etablissement-deja-consignee",
                        "La destruction de fin de contrat de cet établissement est déjà consignée.");
            }
            return TermesDeLInstruction.finDeContrat(demande.donneePar(), demande.recueLe(),
                    contrats.de(identifiant).map(ContratDeLicence::finEffective).orElse(demande.finDuContrat()));
        }
        if (demande.usager() != null && !portes.effaceur().usagerPresent(identifiant, demande.usager())) {
            throw new RessourceIntrouvable("refus.application.donnees.aucun-usager-etablissement-2",
                    "Aucun usager « {{demande}} » dans cet établissement.",
                    ParametreDeRefus.texte("demande", String.valueOf(demande.usager())));
        }
        return new TermesDeLInstruction(CibleDeLaDestruction.usager(demande.usager()), demande.donneePar(),
                demande.recueLe(), demande.echeance());
    }

    /**
     * Un compte visé subsiste-t-il ? Posée dans la transaction de l'effacement, après lui : l'usager
     * agit sous l'UUID de son dossier; au terme du contrat, aucun compte de l'établissement ne doit
     * rester. Les comptes des proches et du milieu de vie ne sont pas visés par une destruction
     * ciblée : ils demeurent, seul leur accès à l'usager disparaît avec lui. L'effacement de pièces jointes
     * ne vise aucun compte : l'usager garde le sien (ADR-0091).
     */
    private boolean compteVisePresent(InstructionDeDestruction instruction) {
        IdentifiantEtablissement etablissement = instruction.consignation().etablissement();
        if (instruction.termes().cible().portee() == PorteeDeLaDestruction.PIECES_JOINTES) {
            return false;
        }
        return instruction.termes().cible().usager()
                .map(usager -> portes.comptes().subsiste(usager.toString(), etablissement))
                .orElseGet(() -> portes.comptes().auMoinsUnDans(etablissement));
    }

    /** Les dates de l'organisme se lisent au calendrier de l'établissement (DYN-05). */
    private Clock horlogeDe(Etablissement etablissement) {
        return horodatage.horlogeDe(etablissement.identifiant());
    }

    private Etablissement charger(String code) {
        return etablissements.parIdentifiant(new IdentifiantEtablissement(code))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.aucun-etablissement-inscrit-sous-code",
                        "Aucun établissement inscrit sous le code « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
    }

    private InstructionDeDestruction instruction(IdentifiantEtablissement etablissement, UUID identifiant) {
        return portes.registre().instruction(etablissement, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.aucune-instruction-destruction-etablissement",
                        "Aucune instruction de destruction « {{identifiant}} » pour cet établissement.",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }
}
