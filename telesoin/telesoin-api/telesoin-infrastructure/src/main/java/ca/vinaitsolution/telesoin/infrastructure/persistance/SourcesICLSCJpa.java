package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les statistiques à transmettre à I-CLSC, lues des services rendus (critère 2.6; addenda 1, Q22 et Q23; ADR-0170,
 * Liquibase 108 et 206). Une version de service rendu produit une statistique si elle vaut — la confirmation, ou une
 * correction approuvée —, si le service a été réalisé (au moins en partie) à cette version ou avant, si l'occurrence
 * a un intervenant assigné, et si le service offert n'est pas marqué hors du SAD (attribut {@code prestationSad} à
 * faux). Les événements des demandes n'en produisent aucune. Directe ou indirecte : l'attribut {@code direct} du mode
 * d'intervention planifié. L'intervenant : l'auteur s'il est assigné à l'occurrence, sinon le premier assigné non
 * retiré (l'assignation la plus ancienne). Une visite à plusieurs (addenda 2, Q25) produit en plus un fait par autre
 * intervenant assigné et non retiré, avec la durée et les actes du service : la clé
 * {@code SRV-PAR:<participant_occurrence>:<numéro de version>} laisse intacte celle du premier,
 * {@code SRV-VER:<version>}, déjà transmise avant l'addenda. Seules partent les statistiques d'un usager qui porte un
 * identifiant du système source I-CLSC (référentiel {@code systeme-source}, code ou code externe {@code ICLSC}); le
 * code du service est son code externe, à défaut son code. Addenda 3, Q19 (Liquibase 340, ADR-0233) : le mode de
 * réalisation de la version, par le code externe de sa valeur — à défaut son code —, non précisé s'il manque.
 *
 * <p>Lu en HQL 6 ({@link StatistiquesICLSCRepository}; ADR-0229, ADR-0259) : mêmes statistiques, mêmes clés, même
 * ordre sur PostgreSQL et sur SQL Server.
 */
@Repository
public class SourcesICLSCJpa implements SourcesICLSC {

    /** Les issues d'une version qui disent le service réalisé, au moins en partie. */
    private static final Set<NatureDeRealisation> REALISEES = Set.of(NatureDeRealisation.REALISE,
            NatureDeRealisation.PARTIELLEMENT_REALISE);

    private final StatistiquesICLSCRepository statistiques;

    public SourcesICLSCJpa(StatistiquesICLSCRepository statistiques) {
        this.statistiques = statistiques;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite) {
        return statistiques.enAttente(etablissement.code(), REALISEES, Limit.of(limite)).stream()
                .map(SourcesICLSCJpa::fait).toList();
    }

    private static FaitICLSC fait(StatistiquesICLSCRepository.StatistiqueLue lue) {
        return new FaitICLSC(lue.cle(), FaitICLSC.Nature.valueOf(lue.nature()), lue.identifiant(), lue.objet(),
                lue.survenu(), lue.service(), new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.valueOf(lue.type()),
                lue.intervenant(), lue.issue().name(), lue.duree(), lue.modeDeRealisation()));
    }

    @Override
    @Transactional
    public void reserver(IdentifiantEtablissement etablissement, FaitICLSC fait, String controle, UUID message) {
        statistiques.save(FaitDeLotICLSCJpa.reserve(etablissement.code(), fait.cle(), controle, message));
    }
}
