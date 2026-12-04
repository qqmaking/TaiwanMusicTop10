/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.util.Locale;

final class ChartCountries {
 static final class Country {
  final String english,label,slug;
  Country(String english,String label){this.english=english;this.label=label;slug=english.toLowerCase(Locale.ROOT).replace(' ','-');}
  String url(){return ChartRegions.BASE+slug;}
  boolean matches(String heading){return heading!=null&&heading.replaceAll("\\s+"," ").trim().equalsIgnoreCase("YouTube Top Music Videos "+english);}
 }
 static final Country[] ALL={
  new Country("Argentina","阿根廷"),
  new Country("Australia","澳洲"),
  new Country("Austria","奧地利"),
  new Country("Belgium","比利時"),
  new Country("Bolivia","玻利維亞"),
  new Country("Brazil","巴西"),
  new Country("Canada","加拿大"),
  new Country("Chile","智利"),
  new Country("Colombia","哥倫比亞"),
  new Country("Costa Rica","哥斯大黎加"),
  new Country("Czechia","捷克"),
  new Country("Denmark","丹麥"),
  new Country("Dominican Republic","多明尼加"),
  new Country("Ecuador","厄瓜多"),
  new Country("Egypt","埃及"),
  new Country("El Salvador","薩爾瓦多"),
  new Country("Estonia","愛沙尼亞"),
  new Country("Finland","芬蘭"),
  new Country("France","法國"),
  new Country("Germany","德國"),
  new Country("Guatemala","瓜地馬拉"),
  new Country("Honduras","宏都拉斯"),
  new Country("Hong Kong","香港"),
  new Country("Hungary","匈牙利"),
  new Country("Iceland","冰島"),
  new Country("India","印度"),
  new Country("Indonesia","印尼"),
  new Country("Ireland","愛爾蘭"),
  new Country("Israel","以色列"),
  new Country("Italy","義大利"),
  new Country("Japan","日本"),
  new Country("Kenya","肯亞"),
  new Country("Luxembourg","盧森堡"),
  new Country("Malaysia","馬來西亞"),
  new Country("Mexico","墨西哥"),
  new Country("New Zealand","紐西蘭"),
  new Country("Nicaragua","尼加拉瓜"),
  new Country("Nigeria","奈及利亞"),
  new Country("Norway","挪威"),
  new Country("Panama","巴拿馬"),
  new Country("Paraguay","巴拉圭"),
  new Country("Peru","秘魯"),
  new Country("Philippines","菲律賓"),
  new Country("Poland","波蘭"),
  new Country("Portugal","葡萄牙"),
  new Country("Romania","羅馬尼亞"),
  new Country("Russia","俄羅斯"),
  new Country("Saudi Arabia","沙烏地阿拉伯"),
  new Country("Serbia","塞爾維亞"),
  new Country("Singapore","新加坡"),
  new Country("South Africa","南非"),
  new Country("South Korea","韓國"),
  new Country("Spain","西班牙"),
  new Country("Sweden","瑞典"),
  new Country("Switzerland","瑞士"),
  new Country("Taiwan","台灣"),
  new Country("Tanzania","坦尚尼亞"),
  new Country("Thailand","泰國"),
  new Country("The Netherlands","荷蘭"),
  new Country("Turkey","土耳其"),
  new Country("Uganda","烏干達"),
  new Country("Ukraine","烏克蘭"),
  new Country("United Arab Emirates","阿拉伯聯合大公國"),
  new Country("United Kingdom","英國"),
  new Country("United States","美國"),
  new Country("Uruguay","烏拉圭"),
  new Country("Vietnam","越南"),
  new Country("Zimbabwe","辛巴威")
 };
 static boolean world(String source){return ChartRegions.SOURCES[3].equals(source);}
}
