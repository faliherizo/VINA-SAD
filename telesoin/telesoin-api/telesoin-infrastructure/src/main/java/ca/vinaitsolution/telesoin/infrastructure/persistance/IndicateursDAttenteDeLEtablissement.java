package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.CiblesDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.rapport.FaitsDesDemandesEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateursDAttente;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Les indicateurs d'attente d'un premier service d'un établissement (addenda 1, Q33; ADR-0175) : les faits des
 * demandes et les cibles de l'établissement, lus ici, puis calculés par le domaine ({@link IndicateursDAttente}).
 *
 * <p>La date de l'indicateur est la fin de la période; les cibles s'y lisent au jour de son dernier instant, au
 * calendrier de l'établissement — une période qui finit à minuit, heure de Gaspé, lit les cibles de la veille.
 */
@Component
public class IndicateursDAttenteDeLEtablissement {

    private final FaitsDesDemandesEnAttente faits;
    private final DepotCiblesDIndicateurs cibles;
    private final CalendrierDesEtablissements calendrier;

    public IndicateursDAttenteDeLEtablissement(FaitsDesDemandesEnAttente faits, DepotCiblesDIndicateurs cibles,
                                               CalendrierDesEtablissements calendrier) {
        this.faits = faits;
        this.cibles = cibles;
        this.calendrier = calendrier;
    }

    public List<List<String>> usagersEnAttente(ContexteAutorisation contexte, PortefeuilleRapport portefeuille) {
        return indicateurs(contexte, portefeuille).usagersEnAttente(faits.faits(contexte, portefeuille),
                portefeuille.fin());
    }

    public List<List<String>> dureesDeLAttente(ContexteAutorisation contexte, PortefeuilleRapport portefeuille) {
        return indicateurs(contexte, portefeuille).dureesDeLAttente(faits.faits(contexte, portefeuille),
                portefeuille.debut(), portefeuille.fin());
    }

    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        return IndicateursDAttente.detail(faits.faits(contexte, portefeuille), portefeuille.fin(), ligne, portee);
    }

    /** US-618 : les demandes qu'une ligne de la durée de l'attente mesure, des mêmes faits que le rapport. */
    public List<LigneDeDetail> detailDeLaDuree(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                               Map<String, String> ligne, PorteeDeLecture portee) {
        return IndicateursDAttente.detailDeLaDuree(faits.faits(contexte, portefeuille), portefeuille.debut(),
                portefeuille.fin(), ligne, portee);
    }

    private IndicateursDAttente indicateurs(ContexteAutorisation contexte, PortefeuilleRapport portefeuille) {
        LocalDate jour = LocalDate.ofInstant(portefeuille.fin().minusNanos(1),
                calendrier.horlogeDe(contexte.etablissement()).getZone());
        return new IndicateursDAttente(CiblesDeLEtablissement.de(cibles.versions(contexte)), jour);
    }
}
