package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModeles;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur des modèles de paramétrage : chaque modèle et chaque rapport est un document JSON
 * sérialisé depuis les types du domaine, relu par eux — jamais une carte non typée.
 */
@Repository
public class DepotModelesJpa implements DepotModeles {

    private final Repositories.ModeleParametrageRepository modeles;
    private final Repositories.RapportApplicationModeleRepository rapports;
    private final ObjectMapper json;

    public DepotModelesJpa(Repositories.ModeleParametrageRepository modeles,
                           Repositories.RapportApplicationModeleRepository rapports, ObjectMapper json) {
        this.modeles = modeles;
        this.rapports = rapports;
        this.json = json;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModeleDeParametrage> tous() {
        return modeles.findAllByOrderByCodeAsc().stream()
                .map(ligne -> lire(ligne.contenu(), ModeleDeParametrage.class)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ModeleDeParametrage> parCode(String code) {
        return modeles.findById(code).map(ligne -> lire(ligne.contenu(), ModeleDeParametrage.class));
    }

    @Override
    @Transactional
    public void enregistrer(ModeleDeParametrage modele) {
        modeles.save(new ModeleParametrageJpa(modele.code(), modele.libelle(), ecrire(modele), modele.capturePar(),
                modele.captureA()));
    }

    @Override
    @Transactional
    public void conserver(RapportDApplication rapport) {
        rapports.save(new RapportApplicationModeleJpa(UUID.randomUUID(), rapport.etablissement().code(),
                rapport.modele(), rapport.appliqueA(), ecrire(rapport)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RapportDApplication> rapportsDe(IdentifiantEtablissement etablissement) {
        return rapports.findByEtablissementOrderByAppliqueADesc(etablissement.code()).stream()
                .map(ligne -> lire(ligne.contenu(), RapportDApplication.class)).toList();
    }

    private String ecrire(Object document) {
        try {
            return json.writeValueAsString(document);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    private <T> T lire(String contenu, Class<T> type) {
        try {
            return json.readValue(contenu, type);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
