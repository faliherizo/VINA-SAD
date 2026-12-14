package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.SituationDeLUsager;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.PieceJustificative;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La carte « Représentation et aptitude » au dossier, pour le personnel (US-646, ADR-0263) : l'âge de l'usager et le
 * seuil retenu, l'inaptitude consignée et son historique, les représentants — en vigueur, à réviser, échus, terminés —,
 * et l'échéance que l'établissement propose à une nouvelle désignation.
 */
public class ConsulterLaRepresentation {

    private final Sources sources;
    private final SituationsDesUsagers situations;

    /** Ce que la consultation lit. */
    public record Sources(DepotUsagers usagers, DepotRepresentations representations, DepotInaptitudes inaptitudes) {
    }

    /**
     * La carte.
     *
     * @param inaptitude l'inaptitude en vigueur, nulle si l'usager est apte
     */
    public record VueRepresentation(int age, int seuil, boolean sousLeSeuil, VueInaptitude inaptitude,
                                    List<VueInaptitude> inaptitudesLevees, List<VueRepresentant> representants,
                                    LocalDate echeanceProposee, Regles regles) {
    }

    /** Ce que l'établissement retient, pour que l'écran le dise. */
    public record Regles(int delaiDeRevueEnMois, int preavisDeRevueEnJours, boolean accesDuParentApresLeSeuil,
                         boolean retraitALEcheance) {
    }

    /** Une inaptitude consignée; levée si {@code leveePar} n'est pas nul. */
    public record VueInaptitude(String identifiant, LocalDate constateeLe, String precision, String consigneePar,
                                Instant consigneeLe, String leveePar, Instant leveeLe) {

        static VueInaptitude de(InaptitudeDeLUsager inaptitude) {
            GesteDuPersonnel consignation = inaptitude.consignation();
            return new VueInaptitude(inaptitude.identifiant().toString(), inaptitude.constateeLe(),
                    inaptitude.precision(), consignation.par(), consignation.le(),
                    inaptitude.levee().map(GesteDuPersonnel::par).orElse(null),
                    inaptitude.levee().map(GesteDuPersonnel::le).orElse(null));
        }
    }

    /**
     * Un représentant.
     *
     * @param qualite valeur du référentiel des qualités, que l'écran nomme
     * @param compte  l'identifiant de connexion du représentant; nul tant que l'invitation attend l'activation
     */
    public record VueRepresentant(String identifiant, String nom, String qualite, String compte, VuePiece piece,
                                  LocalDate echeanceDeRevue, EtatDeLaRepresentation etat, VueGestes gestes,
                                  MotifDeFinDeRepresentation motifDeFin) {
    }

    /** La pièce justificative, nulle si la qualité n'en exige pas et qu'aucune n'a été saisie. */
    public record VuePiece(String nature, String reference) {
    }

    /** Qui a désigné, revu, terminé, et quand. */
    public record VueGestes(String designePar, Instant designeLe, String revuePar, Instant revueLe, String finPar,
                            Instant finLe) {
    }

    public ConsulterLaRepresentation(Sources sources, SituationsDesUsagers situations) {
        this.sources = sources;
        this.situations = situations;
    }

    @Journalise(ActeJournalise.CONSULTER_LA_REPRESENTATION)
    public VueRepresentation consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        AccesAuPortail.exigerLaPermission(contexte);
        Usager fiche = AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        SituationDeLUsager situation = situations.de(contexte, fiche);
        PolitiqueDeRepresentation politique = situations.politique(contexte.etablissement());
        LocalDate jour = situations.geste(contexte).jour();
        List<InaptitudeDeLUsager> inaptitudes = sources.inaptitudes().deLaFiche(contexte, usager);
        return new VueRepresentation(situation.age(), situation.seuil().ans(), situation.sousLeSeuil(),
                inaptitudes.stream().filter(InaptitudeDeLUsager::estEnVigueur).findFirst().map(VueInaptitude::de)
                        .orElse(null),
                inaptitudes.stream().filter(inaptitude -> !inaptitude.estEnVigueur()).map(VueInaptitude::de)
                        .toList(),
                sources.representations().deLaFiche(contexte, usager).stream()
                        .map(representation -> vue(representation, jour, politique.preavisDeRevueEnJours()))
                        .toList(),
                politique.echeanceProposee(jour), new Regles(politique.delaiDeRevueEnMois(),
                        politique.preavisDeRevueEnJours(), politique.accesDuParentApresLeSeuil(),
                        politique.retraitALEcheance()));
    }

    private static VueRepresentant vue(Representation representation, LocalDate jour, int preavis) {
        GesteDuPersonnel designation = representation.designation();
        VueGestes gestes = new VueGestes(designation.par(), designation.le(),
                representation.derniereRevue().map(GesteDuPersonnel::par).orElse(null),
                representation.derniereRevue().map(GesteDuPersonnel::le).orElse(null),
                representation.fin().map(fin -> fin.geste().par()).orElse(null),
                representation.fin().map(fin -> fin.geste().le()).orElse(null));
        UUID qualite = representation.qualite().valeur();
        return new VueRepresentant(representation.identifiant().toString(), representation.nom(), qualite.toString(),
                representation.lien().compte().orElse(null),
                representation.piece().map(ConsulterLaRepresentation::piece).orElse(null),
                representation.echeanceDeRevue(), representation.etatLe(jour, preavis), gestes,
                representation.fin().map(Representation.Fin::motif).orElse(null));
    }

    private static VuePiece piece(PieceJustificative piece) {
        return new VuePiece(piece.nature(), piece.reference());
    }
}
