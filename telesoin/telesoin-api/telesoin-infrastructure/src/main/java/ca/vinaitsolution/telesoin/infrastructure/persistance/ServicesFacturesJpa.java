package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures;
import ca.vinaitsolution.telesoin.infrastructure.persistance.LignesDeFacturesRepository.LigneFacturee;
import ca.vinaitsolution.telesoin.infrastructure.persistance.LignesDeFacturesRepository.ServiceOffert;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur du port {@link ServicesFactures} (critère 7.4; ADR-0071, Liquibase 111; ADR-0229), du côté de la
 * facturation : les lignes des factures de prestataires dont le jour tombe sur la période, l'usager reconnu par son NAM
 * et le service par son code (ou, à défaut, son code externe), comme au rapprochement de la facture, avec les écarts
 * que ce rapprochement a notés. Le prestataire est nommé par la plus récente version de sa fiche.
 *
 * <p>Les sous-requêtes limitées à une ligne de l'adaptateur JDBC deviennent deux lectures de l'établissement — ses
 * services offerts, les noms de ses prestataires — rapprochées ici : rien n'y dépend du dialecte.
 */
@Repository
public class ServicesFacturesJpa implements ServicesFactures {

    private final LignesDeFacturesRepository lignes;

    public ServicesFacturesJpa(LignesDeFacturesRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceFacture> du(ContexteAutorisation contexte, LocalDate du, LocalDate au) {
        String etablissement = contexte.etablissement().code();
        List<LigneFacturee> facturees = lignes.facturees(etablissement, du, au);
        if (facturees.isEmpty()) {
            return List.of();
        }
        List<ServiceOffert> offerts = lignes.servicesOfferts(etablissement);
        Map<UUID, String> noms = new HashMap<>();
        lignes.nomsDesPrestataires(etablissement, du, au).forEach(version -> noms.put(version.partenaire(),
                version.nom()));
        return facturees.stream().map(facturee -> lire(facturee, noms, offerts)).toList();
    }

    private static ServiceFacture lire(LigneFacturee facturee, Map<UUID, String> noms, List<ServiceOffert> offerts) {
        LigneDeFactureJpa ligne = facturee.ligne();
        return new ServiceFacture(facturee.facture().numero(), noms.get(facturee.facture().partenaire()), ligne.rang(),
                Optional.ofNullable(facturee.usager()).map(IdentifiantUsager::new), ligne.jour(),
                service(ligne.service(), offerts).map(IdentifiantValeur::new), ligne.service(),
                ligne.ecartsEnClair());
    }

    /** Le service offert dont c'est le code; à défaut, celui dont c'est le code externe. */
    static Optional<UUID> service(String code, List<ServiceOffert> offerts) {
        return offerts.stream().filter(offert -> code.equals(offert.code())).findFirst()
                .or(() -> offerts.stream().filter(offert -> Objects.equals(code, offert.codeExterne())).findFirst())
                .map(ServiceOffert::valeur);
    }
}
