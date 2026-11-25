package ca.vinaitsolution.telesoin.application.facturation;

import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesDeclaresReconnus;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Les faits du rapprochement d'une facture, auxquels s'ajoutent — si l'établissement le règle, éteint par défaut — les
 * services hors plan qu'un prestataire a déclarés et que l'équipe a reconnus (critère 8.5, ADR-0119) : ils comptent
 * alors comme des services rendus, et la ligne de facture qui les réclame concorde.
 *
 * <p>Éteint, rien ne change : un service déclaré n'est qu'une déclaration tant que les règles de facturation des
 * ententes (9.1) ne disent pas qu'il se paie.
 */
public final class FaitsAvecLesServicesDeclares implements FaitsDeFacturation {

    /** Paramètre du module « facturation ». */
    public static final String PARAMETRE = "facturerLesServicesDeclares";

    private final FaitsDeFacturation faits;
    private final ServicesDeclaresReconnus declares;
    private final Predicate<IdentifiantEtablissement> facture;

    public FaitsAvecLesServicesDeclares(FaitsDeFacturation faits, ServicesDeclaresReconnus declares,
                                        Predicate<IdentifiantEtablissement> facture) {
        this.faits = faits;
        this.declares = declares;
        this.facture = facture;
    }

    @Override
    public FaitsDuPrestataire faits(ContexteAutorisation contexte, UUID partenaire, LocalDate du, LocalDate au,
                                    Set<String> nams) {
        FaitsDuPrestataire lus = faits.faits(contexte, partenaire, du, au, nams);
        if (!facture.test(contexte.etablissement())) {
            return lus;
        }
        List<FaitsDuPrestataire.Realise> realises = new ArrayList<>(lus.realises());
        declares.duPrestataire(contexte, partenaire, du, au).stream()
                .filter(declare -> lus.usagers().containsValue(declare.usager())).forEach(realises::add);
        return new FaitsDuPrestataire(lus.usagers(), lus.services(), lus.couvertures(), lus.tarifs(),
                lus.autorisations(), realises, lus.dejaFactures());
    }
}
