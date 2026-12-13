package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.domain.facturationusagers.Avoir;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EffectifsDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.FacturationDuType;
import ca.vinaitsolution.telesoin.domain.facturationusagers.LigneDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ReleveClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TotauxDuReleve;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Ce que l'API rend de la facturation des usagers (US-630, ADR-0250). Les montants voyagent en texte décimal
 * ({@code "1234.50"}) : un nombre JSON deviendrait un flottant dans le navigateur.
 *
 * <p>Deux familles, deux publics : {@link VueDuReleve} et ses composants ne portent aucun usager — c'est tout ce que
 * l'exploitation de la plateforme reçoit; {@link VueDeLigne} porte un pseudonyme et ne sert que l'établissement.
 */
public final class VuesDeLaFacturationDesUsagers {

    private VuesDeLaFacturationDesUsagers() {
    }

    /** État d'un relevé : calculé à la demande, ou clos et figé. */
    public enum EtatDuReleve { PROVISOIRE, CLOS }

    /**
     * @param coutUnitaireAnnuel {@code null} si l'année n'a pas de coût à la grille
     * @param montant            {@code null} si le relevé ne porte pas de montant
     */
    public record VueDuType(String type, int facturables, String coutUnitaireAnnuel, String montant,
                            long cumulUsagersMois, Long volumeAnnuel, Long consommation, Long ecartAuProrata,
                            boolean alerte) {

        static VueDuType de(FacturationDuType facturation) {
            return new VueDuType(facturation.type().name(), facturation.facturables(),
                    texte(facturation.coutUnitaireAnnuel()), texte(facturation.montant()),
                    facturation.cumul().usagersMois(), facturation.cumul().volumeAnnuel(),
                    facturation.cumul().consommation(), facturation.cumul().ecartAuProrata(),
                    facturation.cumul().alerte());
        }
    }

    /** Les totaux d'un mois : aucun usager, ni nommé ni pseudonymisé. */
    public record VueDesTotaux(String etablissement, String mois, String modele, int anneeDuContrat,
                               int versionDeLaGrille, EffectifsDuMois effectifs, VueDuType courtTerme,
                               VueDuType longTerme, String montantTotal) {

        static VueDesTotaux de(TotauxDuReleve totaux) {
            return new VueDesTotaux(totaux.etablissement().code(), totaux.mois().toString(), totaux.modele().name(),
                    totaux.anneeDuContrat(), totaux.versionDeLaGrille(), totaux.effectifs(),
                    VueDuType.de(totaux.courtTerme()), VueDuType.de(totaux.longTerme()),
                    texte(totaux.montantTotal()));
        }
    }

    /** La clôture : son empreinte, recalculée à la lecture ({@code integre}). */
    public record VueDeLaCloture(String empreinte, Instant closLe, String closPar, int versionDuSel,
                                 boolean integre) {

        static VueDeLaCloture de(ReleveClos releve) {
            return new VueDeLaCloture(releve.empreinte().hex(), releve.closLe(), releve.closPar(),
                    releve.versionDuSel(), releve.estIntegre());
        }
    }

    public record VueDAvoir(int numero, String montant, String motif, Instant emisLe, String emisPar) {

        static VueDAvoir de(Avoir avoir) {
            return new VueDAvoir(avoir.numero(), avoir.montant().toString(), avoir.motif(), avoir.emisLe(),
                    avoir.emisPar());
        }
    }

    /**
     * Un relevé, sans détail d'usager.
     *
     * @param cloture     {@code null} tant que le mois n'est pas clos
     * @param montantNet  montant moins avoirs; {@code null} si le relevé ne porte pas de montant
     */
    public record VueDuReleve(VueDesTotaux totaux, EtatDuReleve etat, VueDeLaCloture cloture,
                              List<VueDAvoir> avoirs, String totalDesAvoirs, String montantNet) {

        public VueDuReleve {
            avoirs = List.copyOf(avoirs);
        }

        static VueDuReleve de(TotauxDuReleve totaux, Optional<ReleveClos> clos, List<Avoir> avoirs) {
            Montant deduit = Avoir.total(avoirs);
            Montant net = totaux.montantTotal() == null ? null : totaux.montantTotal().moins(deduit);
            return new VueDuReleve(VueDesTotaux.de(totaux), clos.isPresent() ? EtatDuReleve.CLOS
                    : EtatDuReleve.PROVISOIRE, clos.map(VueDeLaCloture::de).orElse(null),
                    avoirs.stream().map(VueDAvoir::de).toList(), deduit.toString(), texte(net));
        }
    }

    /** Une ligne du détail, sous pseudonyme : réservée à l'établissement. */
    public record VueDeLigne(String pseudonyme, String type, boolean basculeEnLongTerme) {

        static VueDeLigne de(LigneDuReleve ligne) {
            return new VueDeLigne(ligne.pseudonyme().valeur(), ligne.type().name(), ligne.basculeEnLongTerme());
        }
    }

    /** Un mois clos, dans l'historique d'un établissement. */
    public record VueDuMoisClos(String mois, String montantTotal, String totalDesAvoirs, String montantNet,
                                int facturablesCourtTerme, int facturablesLongTerme, String empreinte,
                                Instant closLe) {

        static VueDuMoisClos de(ReleveClos releve, List<Avoir> avoirs) {
            TotauxDuReleve totaux = releve.totaux();
            Montant deduit = Avoir.total(avoirs);
            return new VueDuMoisClos(totaux.mois().toString(), totaux.montantTotal().toString(), deduit.toString(),
                    totaux.montantTotal().moins(deduit).toString(), totaux.effectifs().facturablesCourtTerme(),
                    totaux.effectifs().facturablesLongTerme(), releve.empreinte().hex(), releve.closLe());
        }
    }

    static String texte(Montant montant) {
        return montant == null ? null : montant.toString();
    }
}
