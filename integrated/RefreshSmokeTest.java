/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
public final class RefreshSmokeTest {
    private static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        ChartRefreshState state=new ChartRefreshState();
        for(String region:ChartRegions.SOURCES)check(state.begin(region),"launch four regions");
        check(state.pending()==4,"four simultaneous requests");
        for(String region:ChartRegions.SOURCES)check(!state.begin(region),"no duplicate in-flight request");
        check(!state.begin("invalid"),"invalid region rejected");
        String first=ChartRegions.SOURCES[0],second=ChartRegions.SOURCES[1];
        state.complete(first,null);
        state.complete(second,"offline");
        check(state.pending()==2,"other regions continue independently");
        check(state.error(first)==null&&"offline".equals(state.error(second)),"error isolated");
        check(state.begin(first),"new foreground entry refreshes completed region");
        check(state.begin(second)&&state.error(second)==null,"retry clears prior failure");
        for(String region:ChartRegions.SOURCES)state.complete(region,null);
        check(state.pending()==0,"all requests completed");
        System.out.println("Four-region launch refresh state tests PASSED");
    }
}
