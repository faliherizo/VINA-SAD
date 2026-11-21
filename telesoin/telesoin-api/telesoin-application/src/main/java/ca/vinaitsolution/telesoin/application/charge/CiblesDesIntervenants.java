package ca.vinaitsolution.telesoin.application.charge;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLaChargeDesTerritoires;
import ca.vinaitsolution.telesoin.domain.organisation.Localisation;
import ca.vinaitsolution.telesoin.domain.organisation.ParametresLocaux;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.ValeurResolue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La charge de cas cible de chaque intervenant (ADR-0024, ADR-0045) : le paramètre
 * « usager.chargeDeCasCibleParIntervenant » résolu à son port d'attache — unité, puis territoire, puis
 * établissement, puis défaut. Sans port d'attache, c'est la valeur de l'établissement qui vaut. Tout est lu
 * une fois par requête.
 */
final class CiblesDesIntervenants {

    /** La cible d'un intervenant, d'où elle vient, et l'unité et le territoire de son port d'attache s'il en a un. */
    record Cible(long valeur, String provenance, Optional<PointDeService> unite) {

        Optional<String> territoire() {
            return unite.map(PointDeService::codeTerritoire);
        }
    }

    private final ParametresLocaux parametres;
    private final LocalDate jour;
    private final Map<String, String> ports;
    private final Map<String, PointDeService> unites;

    CiblesDesIntervenants(AccesAuxCharges acces, ContexteAutorisation contexte) {
        SourcesDesCharges sources = acces.sources();
        this.parametres = sources.parametres().charger(contexte.etablissement(), ConsulterLaChargeDesTerritoires.MODULE);
        this.jour = sources.parametres().aujourdHui(contexte.etablissement());
        this.ports = sources.ailleurs().ports().tous(contexte).stream()
                .collect(Collectors.toMap(PortDAttache::intervenant, PortDAttache::codeUnite));
        this.unites = sources.ailleurs().organisation().pointsDeService(contexte, null).stream()
                .collect(Collectors.toMap(PointDeService::code, Function.identity()));
    }

    LocalDate jour() {
        return jour;
    }

    /** Les intervenants qui ont leur port d'attache dans ce territoire. */
    List<String> attachesAuTerritoire(String territoire) {
        return ports.keySet().stream().filter(intervenant -> de(intervenant).territoire().filter(territoire::equals)
                .isPresent()).sorted().toList();
    }

    Cible de(String intervenant) {
        Optional<PointDeService> unite = Optional.ofNullable(ports.get(intervenant)).map(unites::get);
        List<ValeurResolue> valeurs = unite.map(trouvee -> parametres.resoudre(jour, Localisation.deLUnite(trouvee)))
                .orElseGet(() -> parametres.deLEtablissementLe(jour));
        ValeurResolue cible = valeurs.stream()
                .filter(valeur -> valeur.cle().equals(ConsulterLaChargeDesTerritoires.CHARGE_CIBLE)).findFirst()
                .orElseThrow();
        return new Cible(Long.parseLong(cible.valeur()), cible.niveau(), unite);
    }
}
