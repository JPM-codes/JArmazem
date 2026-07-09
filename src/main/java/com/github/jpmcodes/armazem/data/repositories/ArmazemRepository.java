
package com.github.jpmcodes.armazem.data.repositories;

import com.github.jpmcodes.armazem.JArmazemPlugin;
import com.github.jpmcodes.armazem.data.DatabaseManager;
import com.github.jpmcodes.armazem.data.models.Armazem;
import com.github.jpmcodes.armazem.data.models.ArmazemAmigos;
import com.github.jpmcodes.armazem.data.models.ArmazemCrops;
import com.intellectualcrafters.plot.object.PlotId;
import org.bukkit.Bukkit;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ArmazemRepository implements IArmazemRepository {

    private final JArmazemPlugin plugin;
    private final DatabaseManager db;

    public ArmazemRepository(JArmazemPlugin plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
    }

    // ==========================================
    //   SETUP DAS TABELAS
    // ==========================================

    public void createTables() {
        try (Connection conn = db.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS armazem (" +
                            "  owner    VARCHAR(36) NOT NULL PRIMARY KEY," +
                            "  plot_x   INT NOT NULL," +
                            "  plot_z   INT NOT NULL," +
                            "  last_production   BIGINT NOT NULL" +
                            ") ENGINE=InnoDB DEFAULT CHARSET=utf8;"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS armazem_crops (" +
                            "  id        INT AUTO_INCREMENT PRIMARY KEY," +
                            "  owner     VARCHAR(36) NOT NULL," +
                            "  material  VARCHAR(64) NOT NULL," +
                            "  planted INT NOT NULL DEFAULT 0," +
                            "  stored BIGINT NOT NULL DEFAULT 0," +
                            "  UNIQUE KEY uq_owner_material (owner, material)," +
                            "  FOREIGN KEY (owner) REFERENCES armazem(owner) ON DELETE CASCADE" +
                            ") ENGINE=InnoDB DEFAULT CHARSET=utf8;"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS armazem_amigos (" +
                            "  id       INT AUTO_INCREMENT PRIMARY KEY," +
                            "  owner    VARCHAR(36) NOT NULL," +
                            "  friend   VARCHAR(36) NOT NULL," +
                            "  plot_x   INT NOT NULL," +
                            "  plot_z   INT NOT NULL," +
                            "  UNIQUE KEY uq_owner_friend (owner, friend)," +
                            "  FOREIGN KEY (owner) REFERENCES armazem(owner) ON DELETE CASCADE" +
                            ") ENGINE=InnoDB DEFAULT CHARSET=utf8;"
            );

            plugin.getLogger().info("Tabelas criadas/verificadas com sucesso.");

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao criar tabelas: " + e.getMessage());
        }
    }

    // ==========================================
    //   ARMAZEM
    // ==========================================

    @Override
    public void createArmazem(Armazem armazem) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT IGNORE INTO armazem (owner, plot_x, plot_z, last_production) VALUES (?, ?, ?, ?)"
             )) {

            ps.setString(1, armazem.getOwner());
            ps.setInt(2, armazem.getPlotId().x);
            ps.setInt(3, armazem.getPlotId().y); // PlotId usa .y pro eixo Z
            ps.setLong(4, armazem.getLastProduction());
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao criar armazem: " + e.getMessage());
        }
    }

    @Override
    public Optional<Armazem> findByOwner(String owner) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT * FROM armazem WHERE owner = ?"
             )) {

            ps.setString(1, owner);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                PlotId plotId = new PlotId(rs.getInt("plot_x"), rs.getInt("plot_z"));
                List<ArmazemCrops> crops = findCropsByOwner(owner);
                List<ArmazemAmigos> amigos = findAmigosByOwner(owner);
                return Optional.of(new Armazem(owner, plotId, crops, amigos, rs.getLong("last_production")));
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar armazem: " + e.getMessage());
        }

        return Optional.empty();
    }

    @Override
    public Optional<Armazem> findByPlotId(PlotId plotId) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT * FROM armazem WHERE plot_x = ? AND plot_z = ?"
             )) {

            ps.setInt(1, plotId.x);
            ps.setInt(2, plotId.y);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                String owner = rs.getString("owner");
                List<ArmazemCrops> crops = findCropsByOwner(owner);
                List<ArmazemAmigos> amigos = findAmigosByOwner(owner);
                return Optional.of(new Armazem(owner, plotId, crops, amigos, rs.getLong("last_production")));
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar armazem por plot: " + e.getMessage());
        }

        return Optional.empty();
    }

    @Override
    public void saveArmazem(Armazem armazem) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE armazem SET plot_x = ?, plot_z = ?, last_production = ? WHERE owner = ?"
             )) {

            ps.setInt(1, armazem.getPlotId().x);
            ps.setInt(2, armazem.getPlotId().y);
            ps.setLong(3, armazem.getLastProduction());
            ps.setString(4, armazem.getOwner());
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar armazem: " + e.getMessage());
        }
    }

    @Override
    public void deleteArmazem(String owner) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "DELETE FROM armazem WHERE owner = ?"
             )) {

            ps.setString(1, owner);
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao deletar armazem: " + e.getMessage());
        }
    }

    // ==========================================
    //   CROPS
    // ==========================================

    @Override
    public void saveCrop(String owner, ArmazemCrops crop) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO armazem_crops (owner, material, planted, stored) VALUES (?, ?, ?, ?) " +
                             "ON DUPLICATE KEY UPDATE " +
                             "planted = VALUES(planted), " +
                             "stored = VALUES(stored);"
             )) {

            ps.setString(1, owner);
            ps.setString(2, crop.getMaterial());
            ps.setInt(3, crop.getPlanted());
            ps.setLong(4, crop.getStored());
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao salvar crop: " + e.getMessage());
        }
    }

    @Override
    public void deleteCrop(String owner, String material) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE armazem_crops SET stored = 0 WHERE owner = ? and material = ?"
             )) {

            ps.setString(1, owner);
            ps.setString(2, material);
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao zerar stored da crop: " + e.getMessage());
        }
    }

    @Override
    public List<ArmazemCrops> findCropsByOwner(String owner) {
        List<ArmazemCrops> crops = new ArrayList<>();

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT material, planted, stored FROM armazem_crops WHERE owner = ?"
             )) {

            ps.setString(1, owner);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                crops.add(new ArmazemCrops(
                        rs.getString("material"),
                        rs.getInt("planted"),
                        rs.getLong("stored")
                ));
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar crops: " + e.getMessage());
        }

        return crops;
    }

    @Override
    public void updateLastProduction(String owner, long timestamp) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE armazem SET last_production = ? WHERE owner = ?"
             )) {

            ps.setLong(1, timestamp);
            ps.setString(2, owner);
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao atualizar lastProduction: " + e.getMessage());
        }
    }

    @Override
    public void updatePlanted(String owner, String material, int planted) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE armazem_crops SET planted = ? WHERE owner = ? AND material = ?"
             )) {

            ps.setInt(1, planted);
            ps.setString(2, owner);
            ps.setString(3, material);

            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao atualizar planted: " + e.getMessage());
        }
    }

    @Override
    public void addStored(String owner, String material, long amount) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE armazem_crops SET stored = stored + ? WHERE owner = ? AND material = ?"
             )) {

            ps.setLong(1, amount);
            ps.setString(2, owner);
            ps.setString(3, material);

            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao adicionar stored: " + e.getMessage());
        }
    }

    // ==========================================
    //   AMIGOS
    // ==========================================

    @Override
    public void addAmigo(String owner, ArmazemAmigos amigo) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT IGNORE INTO armazem_amigos (owner, friend, plot_x, plot_z) VALUES (?, ?, ?, ?)"
             )) {

            ps.setString(1, owner);
            ps.setString(2, amigo.getFriend());
            ps.setInt(3, amigo.getPlotId().x);
            ps.setInt(4, amigo.getPlotId().y);
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao adicionar amigo: " + e.getMessage());
        }
    }

    @Override
    public void removeAmigo(String owner, String friend) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "DELETE FROM armazem_amigos WHERE owner = ? AND friend = ?"
             )) {

            ps.setString(1, owner);
            ps.setString(2, friend);
            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao remover amigo: " + e.getMessage());
        }
    }

    @Override
    public List<ArmazemAmigos> findAmigosByOwner(String owner) {
        List<ArmazemAmigos> amigos = new ArrayList<>();

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT friend, plot_x, plot_z FROM armazem_amigos WHERE owner = ?"
             )) {

            ps.setString(1, owner);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                amigos.add(new ArmazemAmigos(
                        rs.getString("friend"),
                        new PlotId(rs.getInt("plot_x"), rs.getInt("plot_z"))
                ));
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao buscar amigos: " + e.getMessage());
        }

        return amigos;
    }

    @Override
    public boolean isAmigo(String owner, String friend) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT 1 FROM armazem_amigos WHERE owner = ? AND friend = ? LIMIT 1"
             )) {

            ps.setString(1, owner);
            ps.setString(2, friend);
            ResultSet rs = ps.executeQuery();
            return rs.next();

        } catch (SQLException e) {
            plugin.getLogger().severe("Erro ao verificar amigo: " + e.getMessage());
        }

        return false;
    }
}