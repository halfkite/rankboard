package cn.bamgdam.rankboard;

import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

public final class CommandRegression {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        try {
            var team = new Scoreboard().addPlayerTeam("test");
            var set = PlayerNameColors.class.getDeclaredMethod("setTeamColor", PlayerTeam.class, ChatFormatting.class);
            set.setAccessible(true);
            for (var color : TeamColor.values()) {
                set.invoke(null, team, ChatFormatting.valueOf(color.name()));
                if (team.getColor().orElseThrow() != color) throw new AssertionError(color);
            }
            System.out.println("TEAM_COLOR_OK " + TeamColor.values().length);
        } finally {
            net.minecraft.util.Util.shutdownExecutors();
            net.minecraft.util.Util.shutdownTimeSource();
        }
    }
}
