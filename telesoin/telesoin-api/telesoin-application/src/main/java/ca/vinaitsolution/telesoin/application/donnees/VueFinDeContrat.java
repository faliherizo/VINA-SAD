package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReception;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.SituationDeLExtraction;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * La fin de contrat d'un établissement, telle que l'exploitation la suit (FONC-S05).
 *
 * @param delaiEnJours délai contractuel (Contrat 10.06), rendu pour que l'écran ne le recopie pas
 * @param remise       nulle tant que le paquet n'est pas remis
 * @param accuse       nul tant que l'organisme n'a pas accusé réception
 * @param paquets      paquets produits depuis l'engagement, seuls admissibles à la remise
 */
public record VueFinDeContrat(String code, Instant engageeA, String engageePar, LocalDate expiration,
                              LocalDate echeance, int delaiEnJours, long joursRestants,
                              SituationDeLExtraction situation, VueRemise remise, VueAccuse accuse,
                              List<VuePaquet> paquets) {

    public record VueRemise(UUID paquet, String empreinte, Instant remiseA, String remisePar, String moyen) {

        static VueRemise de(RemiseDeFinDeContrat remise) {
            return new VueRemise(remise.paquet(), remise.empreinte().valeur(), remise.remiseA(),
                    remise.remisePar(), remise.moyen());
        }
    }

    public record VueAccuse(String code, Instant accuseA, String signataire, String fonction) {

        static VueAccuse de(String code, AccuseDeReception accuse) {
            return new VueAccuse(code, accuse.accuseA(), accuse.signataire(), accuse.fonction());
        }
    }

    static VueFinDeContrat de(FinDeContrat fin, List<VuePaquet> paquets, Clock horloge) {
        String code = fin.etablissement().code();
        return new VueFinDeContrat(code, fin.engagement().engageeA(), fin.engagement().engageePar(),
                fin.engagement().expiration(), fin.engagement().echeance(), FinDeContrat.DELAI_D_EXTRACTION_EN_JOURS,
                fin.joursRestants(horloge), fin.situation(horloge),
                fin.remise().map(VueRemise::de).orElse(null),
                fin.accuse().map(accuse -> VueAccuse.de(code, accuse)).orElse(null),
                paquets);
    }
}
