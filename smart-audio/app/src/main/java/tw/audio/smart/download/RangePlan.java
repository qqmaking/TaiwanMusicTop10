/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.audio.smart.download;
import java.util.*;
import java.util.regex.*;

final class RangePlan {
 static final long THRESHOLD=1_000_000L, MAX=8L*1024*1024*1024;
 static final Pattern RANGE=Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)");
 static final class Part {
  final int number;final long start,end;
  Part(int n,long s,long e){number=n;start=s;end=e;}
  long size(){return end-start+1;}
 }
 static boolean strong(String etag){
  return etag!=null&&etag.length()>=2&&etag.length()<=1024&&etag.charAt(0)=='"'&&etag.charAt(etag.length()-1)=='"'&&!etag.substring(1,etag.length()-1).contains("\"")&&etag.indexOf('\r')<0&&etag.indexOf('\n')<0;
 }
 static int threads(long size){return size<=THRESHOLD?1:size<16L*1024*1024?4:8;}
 static List<Part> parts(long size){
  if(size<=THRESHOLD||size>MAX)throw new IllegalArgumentException("size");
  int workers=threads(size);
  long chunk=Math.max((size+1023)/1024,Math.min(8L*1024*1024,Math.max(256L*1024,(size+workers-1)/workers)));
  ArrayList<Part> list=new ArrayList<>();
  for(long start=0;start<size;start+=chunk)list.add(new Part(list.size(),start,Math.min(size-1,start+chunk-1)));
  return list;
 }
 static long total(String header,long start,long end){
  if(header==null)return -1;Matcher m=RANGE.matcher(header.trim());if(!m.matches())return -1;
  try{long a=Long.parseLong(m.group(1)),b=Long.parseLong(m.group(2)),n=Long.parseLong(m.group(3));return a==start&&b==end&&n>b&&a>=0&&b>=a?n:-1;}catch(NumberFormatException e){return -1;}
 }
 static String filename(String s){
  if(s==null)s="";s=s.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}]","_").trim().replaceAll("^\\.+","");
  if(s.length()>120)s=s.substring(0,120);return s.isEmpty()?"download.bin":s;
 }
}
