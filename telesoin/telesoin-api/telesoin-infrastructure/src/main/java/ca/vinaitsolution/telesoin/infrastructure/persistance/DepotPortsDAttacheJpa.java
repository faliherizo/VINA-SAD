package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des ports d'attache (critère 1.3; ADR-0229). Chaque lecture est filtrée sur l'établissement du
 * contexte, et la base cloisonne en plus chaque ligne : un intervenant d'un établissement n'est jamais lu depuis un
 * autre.
 */
@Repository
public class DepotPortsDAttacheJpa implements DepotPortsDAttache {

    private final PortsDAttacheRepository ports;

    public DepotPortsDAttacheJpa(PortsDAttacheRepository ports) {
        this.ports = ports;
    }

    @Override
    @Transactional
    public void enregistrer(PortDAttache port) {
        ports.findById(cle(port.etablissement().code(), port.intervenant())).ifPresentOrElse(
                ligne -> ligne.rattacherA(port.codeUnite()),
                () -> ports.save(new PortDAttacheJpa(port)));
    }

    @Override
    @Transactional
    public void retirer(ContexteAutorisation contexte, String intervenant) {
        // Sans ligne visible — absente, ou d'un autre établissement que la base masque —, rien n'est supprimé.
        ports.deleteById(cle(contexte.etablissement().code(), intervenant.trim()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PortDAttache> de(ContexteAutorisation contexte, String intervenant) {
        return ports.findById(cle(contexte.etablissement().code(), intervenant.trim()))
                .map(PortDAttacheJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PortDAttache> tous(ContexteAutorisation contexte) {
        return ports.findByEtablissementOrderByIntervenantAsc(contexte.etablissement().code()).stream()
                .map(PortDAttacheJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> intervenantsParUnite(ContexteAutorisation contexte) {
        Map<String, Long> parUnite = new TreeMap<>();
        ports.effectifsParUnite(contexte.etablissement().code())
                .forEach(effectif -> parUnite.put(effectif.unite(), effectif.intervenants()));
        return parUnite;
    }

    private static PortDAttacheJpa.Cle cle(String etablissement, String intervenant) {
        return new PortDAttacheJpa.Cle(etablissement, intervenant);
    }
}
